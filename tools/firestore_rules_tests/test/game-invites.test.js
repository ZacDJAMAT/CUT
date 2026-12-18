// Règles Firestore des invitations à un combat en ligne (gameInvites), sur l'émulateur : cas autorisés et refus clés.
// Lancement : voir ../README.md (projet demo-cut, jamais le vrai projet).
import { after, afterEach, before, beforeEach, describe, test } from 'node:test';
import { readFileSync } from 'node:fs';
import { assertFails, assertSucceeds, initializeTestEnvironment } from '@firebase/rules-unit-testing';
import {
  Timestamp, collection, deleteDoc, doc, getDoc, getDocs, query, serverTimestamp, setDoc, setLogLevel, updateDoc, where,
  writeBatch,
} from 'firebase/firestore';

const CODE = 'ABC234';
const DAY_MS = 24 * 3600 * 1000;
const MINUTE_MS = 60 * 1000;
const NAMES = { alice: 'Alice', bob: 'Bob', carol: 'Carol', dave: 'Dave', erin: 'Erin' };

let env;
const db = (uid) => (uid ? env.authenticatedContext(uid) : env.unauthenticatedContext()).firestore();
const alice = () => db('alice');
const bob = () => db('bob');
const carol = () => db('carol');
const inviteRef = (store, from, to) => doc(store, 'gameInvites', `${from}_${to}`);
const limitsRef = (store, uid) => doc(store, 'users', uid, 'social', 'limits');
const matchRef = (store, code = CODE) => doc(store, 'onlineMatches', code);

const newInvite = (from, to, overrides = {}) => ({
  from, to, fromName: 'Hôte', code: CODE, createdAt: serverTimestamp(),
  expiresAt: Timestamp.fromMillis(Date.now() + 30 * MINUTE_MS), ...overrides,
});
const match = (overrides = {}) => ({
  seatA: 'alice', nameA: 'Hôte', deckA: Array.from({ length: 12 }, (_, i) => String(i + 1)), rulesVersion: 1,
  catalogVersion: 5, seedHash: '0'.repeat(64), status: 'waiting', createdAt: Timestamp.now(),
  expiresAt: Timestamp.fromMillis(Date.now() + DAY_MS), ...overrides,
});

/** Écritures sans les règles (préparation). */
async function seed(write) { await env.withSecurityRulesDisabled(async (ctx) => write(ctx.firestore())); }

/** Salon de l'hôte écrit sans les règles, pour pouvoir le vieillir ou le dire déjà rejoint. */
async function seedMatch(overrides = {}, code = CODE) { await seed((store) => setDoc(matchRef(store, code), match(overrides))); }

/** Compteur anti-spam vieilli de 6 s : l'invitation suivante n'est plus « trop tôt ». */
async function ageLimits(uid, ageMs = 6 * 1000) {
  await seed((store) => setDoc(limitsRef(store, uid), { lastInviteAt: Timestamp.fromMillis(Date.now() - ageMs) }));
}

/** Invitation comme l'app : compteur et invitation dans le même batch. */
function invite(store, from, to, overrides = {}) {
  const batch = writeBatch(store);
  batch.set(limitsRef(store, from), { lastInviteAt: serverTimestamp() }, { merge: true });
  batch.set(inviteRef(store, from, to), newInvite(from, to, overrides));
  return batch.commit();
}

before(async () => {
  // Les refus attendus ne sont pas des erreurs du test : le journal du SDK les tairait mal
  setLogLevel('silent');
  const [hostName, port] = (process.env.FIRESTORE_EMULATOR_HOST ?? '127.0.0.1:8085').split(':');
  env = await initializeTestEnvironment({
    projectId: 'demo-cut',
    firestore: { rules: readFileSync(new URL('../../../firestore.rules', import.meta.url), 'utf8'), host: hostName, port: Number(port) },
  });
});
// alice est amie de bob et d'erin des deux côtés ; carol n'a que la fiche d'alice ; dave n'est l'ami de personne
beforeEach(async () => {
  await seed(async (store) => {
    for (const [uid, displayName] of Object.entries(NAMES)) {
      await setDoc(doc(store, 'users', uid), { displayName, role: 'player', createdAt: Timestamp.now() });
    }
    const link = (a, b) => setDoc(doc(store, 'users', a, 'friends', b), { name: NAMES[b], since: Timestamp.now() });
    await link('alice', 'bob');
    await link('bob', 'alice');
    await link('alice', 'erin');
    await link('erin', 'alice');
    await link('alice', 'carol');
  });
  await seedMatch();
});
afterEach(async () => { await env.clearFirestore(); });
after(async () => { await env.cleanup(); });

describe('envoi', () => {
  test("invitation entre amis, lue par les deux, listée par l'invité", async () => {
    await assertSucceeds(invite(alice(), 'alice', 'bob'));
    await assertSucceeds(getDoc(inviteRef(alice(), 'alice', 'bob')));
    await assertSucceeds(getDoc(inviteRef(bob(), 'alice', 'bob')));
    await assertSucceeds(getDocs(query(collection(bob(), 'gameInvites'), where('to', '==', 'bob'))));
  });

  test('plusieurs invitations pour un même salon, et réinvitation du même ami', async () => {
    await assertSucceeds(invite(alice(), 'alice', 'bob'));
    await ageLimits('alice');
    await assertSucceeds(invite(alice(), 'alice', 'erin'));
    await ageLimits('alice');
    await assertSucceeds(invite(alice(), 'alice', 'bob'));
  });

  test("invitation refusée : non-ami, ami d'un seul côté, à soi-même", async () => {
    await assertFails(invite(alice(), 'alice', 'dave'));
    await assertFails(invite(alice(), 'alice', 'carol'));
    await assertFails(invite(alice(), 'alice', 'alice'));
  });

  test("invitation refusée : salon d'autrui, salon inconnu", async () => {
    await seedMatch({ seatA: 'bob', nameA: 'Hôte' }, 'XYZ789');
    await assertFails(invite(alice(), 'alice', 'bob', { code: 'XYZ789' }));
    await assertFails(invite(bob(), 'bob', 'alice'));
    await assertFails(invite(alice(), 'alice', 'bob', { code: 'QQQ999' }));
    await assertFails(invite(alice(), 'alice', 'bob', { code: 'abc234' }));
  });

  test('invitation refusée : salon déjà rejoint', async () => {
    await seedMatch({ status: 'joined' });
    await assertFails(invite(alice(), 'alice', 'bob'));
  });

  test('invitation refusée : salon de plus de 15 minutes', async () => {
    await seedMatch({ createdAt: Timestamp.fromMillis(Date.now() - 16 * MINUTE_MS) });
    await assertFails(invite(alice(), 'alice', 'bob'));
  });

  test("invitation refusée : fromName différent du nom de l'hôte, pour autrui, date du client, expiration > 1 h, champ en trop", async () => {
    await assertFails(invite(alice(), 'alice', 'bob', { fromName: 'Alice' }));
    await assertFails(invite(alice(), 'alice', 'bob', { from: 'erin' }));
    await assertFails(invite(alice(), 'alice', 'bob', { createdAt: Timestamp.now() }));
    await assertFails(invite(alice(), 'alice', 'bob', { expiresAt: Timestamp.fromMillis(Date.now() + 61 * MINUTE_MS) }));
    await assertFails(invite(alice(), 'alice', 'bob', { bonus: 1 }));
    await assertFails(setDoc(doc(alice(), 'gameInvites', 'alice_erin'), newInvite('alice', 'bob')));
  });

  test('invitation refusée sans compteur anti-spam', async () => {
    await assertFails(setDoc(inviteRef(alice(), 'alice', 'bob'), newInvite('alice', 'bob')));
  });

  test('deux invitations à moins de 5 s : la seconde est refusée', async () => {
    await assertSucceeds(invite(alice(), 'alice', 'bob'));
    await assertFails(invite(alice(), 'alice', 'erin'));
    await ageLimits('alice', 4 * 1000);
    await assertFails(invite(alice(), 'alice', 'erin'));
    await ageLimits('alice');
    await assertSucceeds(invite(alice(), 'alice', 'erin'));
  });
});

describe('lecture et suppression', () => {
  test('lecture et liste refusées à un tiers', async () => {
    await assertSucceeds(invite(alice(), 'alice', 'bob'));
    await assertFails(getDoc(inviteRef(carol(), 'alice', 'bob')));
    await assertFails(getDocs(query(collection(carol(), 'gameInvites'), where('to', '==', 'bob'))));
    await assertFails(getDocs(collection(carol(), 'gameInvites')));
    await assertFails(getDocs(query(collection(carol(), 'gameInvites'), where('from', '==', 'alice'))));
    await assertFails(getDocs(collection(alice(), 'gameInvites')));
  });

  test("l'expéditeur liste ses invitations, même à un ancien ami, et les supprime (suppression du compte)", async () => {
    await assertSucceeds(invite(alice(), 'alice', 'bob'));
    // L'amitié est retirée : l'invitation reste, l'expéditeur la retrouve par la liste
    await seed(async (store) => {
      await deleteDoc(doc(store, 'users', 'alice', 'friends', 'bob'));
      await deleteDoc(doc(store, 'users', 'bob', 'friends', 'alice'));
    });
    const sent = await assertSucceeds(getDocs(query(collection(alice(), 'gameInvites'), where('from', '==', 'alice'))));
    if (sent.size !== 1) throw new Error(`une invitation attendue, ${sent.size} lue(s)`);
    await assertSucceeds(deleteDoc(inviteRef(alice(), 'alice', 'bob')));
  });

  test("l'invité ne modifie pas l'invitation", async () => {
    await assertSucceeds(invite(alice(), 'alice', 'bob'));
    await assertFails(updateDoc(inviteRef(bob(), 'alice', 'bob'), { code: 'XYZ789' }));
  });

  test("suppression par l'expéditeur ou l'invité, pas par un tiers", async () => {
    await assertSucceeds(invite(alice(), 'alice', 'bob'));
    await assertFails(deleteDoc(inviteRef(carol(), 'alice', 'bob')));
    await assertSucceeds(deleteDoc(inviteRef(bob(), 'alice', 'bob')));
    await ageLimits('alice');
    await assertSucceeds(invite(alice(), 'alice', 'bob'));
    await assertSucceeds(deleteDoc(inviteRef(alice(), 'alice', 'bob')));
  });
});
