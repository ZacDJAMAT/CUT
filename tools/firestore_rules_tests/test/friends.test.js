// Règles Firestore des amis (friendCodes, social, friendRequests, friends), sur l'émulateur : cas autorisés et refus clés.
// Lancement : voir ../README.md (projet demo-cut, jamais le vrai projet).
import { after, afterEach, before, beforeEach, describe, test } from 'node:test';
import { readFileSync } from 'node:fs';
import { assertFails, assertSucceeds, initializeTestEnvironment } from '@firebase/rules-unit-testing';
import {
  Timestamp, collection, deleteDoc, doc, getDoc, getDocs, query, serverTimestamp, setDoc, setLogLevel, updateDoc, where,
  writeBatch,
} from 'firebase/firestore';

const DAY_MS = 24 * 3600 * 1000;
const NAMES = { alice: 'Alice', bob: 'Bob', carol: 'Carol' };
const CODE = 'ABCD2345';

let env;
const db = (uid) => (uid ? env.authenticatedContext(uid) : env.unauthenticatedContext()).firestore();
const alice = () => db('alice');
const bob = () => db('bob');
const carol = () => db('carol');
const codeRef = (store, code = CODE) => doc(store, 'friendCodes', code);
const socialRef = (store, uid, name) => doc(store, 'users', uid, 'social', name);
const requestRef = (store, from, to) => doc(store, 'friendRequests', `${from}_${to}`);
const friendRef = (store, uid, fid) => doc(store, 'users', uid, 'friends', fid);

const newRequest = (from, to, overrides = {}) => ({
  from, to, fromName: NAMES[from], status: 'pending', createdAt: serverTimestamp(),
  expiresAt: Timestamp.fromMillis(Date.now() + 30 * DAY_MS), ...overrides,
});
const friendDoc = (name, overrides = {}) => ({ name, since: serverTimestamp(), ...overrides });

/** Écritures sans les règles (préparation). */
async function seed(write) { await env.withSecurityRulesDisabled(async (ctx) => write(ctx.firestore())); }

/** Compteur anti-spam vieilli de [ageMs] : la demande suivante n'est plus « trop tôt ». */
async function ageLimits(uid, ageMs = 11 * 1000) {
  await seed((store) => setDoc(socialRef(store, uid, 'limits'), { lastRequestAt: Timestamp.fromMillis(Date.now() - ageMs) }));
}

/** Demande comme l'app : compteur et demande dans le même batch. */
function sendRequest(store, from, to, overrides = {}) {
  const batch = writeBatch(store);
  batch.set(socialRef(store, from, 'limits'), { lastRequestAt: serverTimestamp() }, { merge: true });
  batch.set(requestRef(store, from, to), newRequest(from, to, overrides));
  return batch.commit();
}

/** Acceptation par [me] de la demande [friend]_[me] : deux fiches, demande et éventuelle demande inverse supprimées. */
function accept(store, me, friend, { myName = NAMES[me], friendName = NAMES[friend], consume = true, mirror = true } = {}) {
  const batch = writeBatch(store);
  batch.set(friendRef(store, me, friend), friendDoc(friendName));
  if (mirror) batch.set(friendRef(store, friend, me), friendDoc(myName));
  if (consume) batch.delete(requestRef(store, friend, me));
  batch.delete(requestRef(store, me, friend));
  return batch.commit();
}

function createCode(store, uid, code = CODE, owner = uid) {
  const batch = writeBatch(store);
  batch.set(codeRef(store, code), { uid: owner, createdAt: serverTimestamp() });
  batch.set(socialRef(store, owner, 'code'), { code, createdAt: serverTimestamp() });
  return batch.commit();
}

async function friends(a, b) {
  await seed(async (store) => {
    await setDoc(friendRef(store, a, b), { name: NAMES[b], since: Timestamp.now() });
    await setDoc(friendRef(store, b, a), { name: NAMES[a], since: Timestamp.now() });
  });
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
beforeEach(async () => {
  await seed(async (store) => {
    for (const [uid, displayName] of Object.entries(NAMES)) {
      await setDoc(doc(store, 'users', uid), { displayName, role: 'player', createdAt: Timestamp.now() });
    }
  });
});
afterEach(async () => { await env.clearFirestore(); });
after(async () => { await env.cleanup(); });

describe('code ami', () => {
  test('création du code et de sa fiche dans le même batch, lecture par tout compte', async () => {
    await assertSucceeds(createCode(alice(), 'alice'));
    await assertSucceeds(getDoc(codeRef(carol())));
    await assertSucceeds(getDoc(codeRef(carol(), 'ZZZZ9999')));
    await assertSucceeds(getDoc(socialRef(alice(), 'alice', 'code')));
    await assertFails(getDoc(codeRef(db(null))));
    await assertFails(getDoc(socialRef(bob(), 'alice', 'code')));
  });

  test('un seul code par compte, un code pris ne se reprend pas', async () => {
    await assertSucceeds(createCode(alice(), 'alice'));
    await assertFails(createCode(alice(), 'alice', 'WXYZ6789'));
    await assertFails(createCode(bob(), 'bob'));
    await assertFails(updateDoc(codeRef(alice()), { uid: 'alice' }));
  });

  test("création refusée : pour autrui, mauvais format, sans fiche, fiche discordante, champ en trop", async () => {
    await assertFails(createCode(alice(), 'alice', CODE, 'bob'));
    await assertFails(createCode(alice(), 'alice', 'ABCD234'));
    await assertFails(createCode(alice(), 'alice', 'ABCD2341'));
    await assertFails(createCode(alice(), 'alice', 'abcd2345'));
    await assertFails(setDoc(codeRef(alice()), { uid: 'alice', createdAt: serverTimestamp() }));
    await assertFails(setDoc(socialRef(alice(), 'alice', 'code'), { code: CODE, createdAt: serverTimestamp() }));
    const store = alice();
    const batch = writeBatch(store);
    batch.set(codeRef(store), { uid: 'alice', createdAt: serverTimestamp() });
    batch.set(socialRef(store, 'alice', 'code'), { code: 'WXYZ6789', createdAt: serverTimestamp() });
    await assertFails(batch.commit());
    const extra = writeBatch(store);
    extra.set(codeRef(store), { uid: 'alice', createdAt: serverTimestamp(), bonus: 1 });
    extra.set(socialRef(store, 'alice', 'code'), { code: CODE, createdAt: serverTimestamp() });
    await assertFails(extra.commit());
  });

  test('pas de liste des codes', async () => {
    await assertSucceeds(createCode(alice(), 'alice'));
    await assertFails(getDocs(collection(alice(), 'friendCodes')));
    await assertFails(getDocs(query(collection(alice(), 'friendCodes'), where('uid', '==', 'alice'))));
  });

  test('suppression par le propriétaire seul', async () => {
    await assertSucceeds(createCode(alice(), 'alice'));
    await assertFails(deleteDoc(codeRef(bob())));
    await assertFails(deleteDoc(socialRef(bob(), 'alice', 'code')));
    await assertSucceeds(deleteDoc(codeRef(alice())));
    await assertSucceeds(deleteDoc(socialRef(alice(), 'alice', 'code')));
  });
});

describe('compteur anti-spam', () => {
  test("seules les dates serveur, pas d'autre clé, pas de lecture par autrui", async () => {
    await assertFails(setDoc(socialRef(alice(), 'alice', 'limits'), { lastRequestAt: Timestamp.now() }));
    await assertFails(setDoc(socialRef(alice(), 'alice', 'limits'), { lastRequestAt: serverTimestamp(), bonus: 1 }));
    await assertFails(setDoc(socialRef(alice(), 'bob', 'limits'), { lastRequestAt: serverTimestamp() }));
    await assertSucceeds(setDoc(socialRef(alice(), 'alice', 'limits'), { lastRequestAt: serverTimestamp() }));
    await assertSucceeds(getDoc(socialRef(alice(), 'alice', 'limits')));
    await assertFails(getDoc(socialRef(bob(), 'alice', 'limits')));
    await assertFails(deleteDoc(socialRef(alice(), 'alice', 'limits')));
  });

  test("suppression par soi seul, une fois le profil supprimé (suppression du compte)", async () => {
    await assertSucceeds(setDoc(socialRef(alice(), 'alice', 'limits'), { lastRequestAt: serverTimestamp() }));
    // Profil encore là : le compteur ne se remet pas à zéro
    await assertFails(deleteDoc(socialRef(alice(), 'alice', 'limits')));
    await assertSucceeds(deleteDoc(doc(alice(), 'users', 'alice')));
    await assertFails(deleteDoc(socialRef(bob(), 'alice', 'limits')));
    await assertSucceeds(deleteDoc(socialRef(alice(), 'alice', 'limits')));
  });
});

describe('demandes', () => {
  test("demande envoyée, lue et listée par l'expéditeur et le destinataire", async () => {
    await assertSucceeds(sendRequest(alice(), 'alice', 'bob'));
    await assertSucceeds(getDoc(requestRef(alice(), 'alice', 'bob')));
    await assertSucceeds(getDoc(requestRef(bob(), 'alice', 'bob')));
    await assertSucceeds(getDocs(query(collection(bob(), 'friendRequests'), where('to', '==', 'bob'))));
    await assertSucceeds(getDocs(query(collection(alice(), 'friendRequests'), where('from', '==', 'alice'))));
    // Demande absente : lisible par les deux comptes concernés seulement
    await assertSucceeds(getDoc(requestRef(bob(), 'bob', 'alice')));
    await assertFails(getDoc(requestRef(carol(), 'bob', 'alice')));
  });

  test('lecture et liste refusées à un tiers', async () => {
    await assertSucceeds(sendRequest(alice(), 'alice', 'bob'));
    await assertFails(getDoc(requestRef(carol(), 'alice', 'bob')));
    await assertFails(getDocs(query(collection(carol(), 'friendRequests'), where('to', '==', 'bob'))));
    await assertFails(getDocs(collection(carol(), 'friendRequests')));
  });

  test('demande refusée : à soi-même, compte inconnu, déjà amis', async () => {
    await assertFails(sendRequest(alice(), 'alice', 'alice'));
    await assertFails(sendRequest(alice(), 'alice', 'ghost'));
    await friends('alice', 'bob');
    await assertFails(sendRequest(alice(), 'alice', 'bob'));
  });

  test("demande refusée : faux fromName, pour autrui, statut, date du client, champ en trop", async () => {
    await assertFails(sendRequest(alice(), 'alice', 'bob', { fromName: 'Bob' }));
    await assertFails(sendRequest(alice(), 'alice', 'bob', { from: 'carol' }));
    await assertFails(sendRequest(alice(), 'alice', 'bob', { status: 'declined' }));
    await assertFails(sendRequest(alice(), 'alice', 'bob', { createdAt: Timestamp.now() }));
    await assertFails(sendRequest(alice(), 'alice', 'bob', { bonus: 1 }));
    await assertFails(setDoc(doc(alice(), 'friendRequests', 'alice_carol'), newRequest('alice', 'bob')));
  });

  test("expiration imposée entre 29 et 31 jours : l'expéditeur ne raccourcit pas le blocage d'un refus", async () => {
    await assertFails(sendRequest(alice(), 'alice', 'bob', { expiresAt: Timestamp.fromMillis(Date.now() + 1000) }));
    await assertFails(sendRequest(alice(), 'alice', 'bob', { expiresAt: Timestamp.fromMillis(Date.now() + 28 * DAY_MS) }));
    await assertFails(sendRequest(alice(), 'alice', 'bob', { expiresAt: Timestamp.fromMillis(Date.now() + 32 * DAY_MS) }));
    await assertFails(sendRequest(alice(), 'alice', 'bob', { expiresAt: Timestamp.fromMillis(Date.now() + 61 * DAY_MS) }));
    await assertFails(sendRequest(alice(), 'alice', 'bob', { expiresAt: 'bientôt' }));
    await assertSucceeds(sendRequest(alice(), 'alice', 'bob', { expiresAt: Timestamp.fromMillis(Date.now() + 30 * DAY_MS) }));
  });

  test('demande refusée sans compteur anti-spam', async () => {
    await assertFails(setDoc(requestRef(alice(), 'alice', 'bob'), newRequest('alice', 'bob')));
  });

  test('deux demandes à moins de 10 s : la seconde est refusée', async () => {
    await assertSucceeds(sendRequest(alice(), 'alice', 'bob'));
    await assertFails(sendRequest(alice(), 'alice', 'carol'));
    await ageLimits('alice', 9 * 1000);
    await assertFails(sendRequest(alice(), 'alice', 'carol'));
    await ageLimits('alice');
    await assertSucceeds(sendRequest(alice(), 'alice', 'carol'));
  });

  test('doublon refusé', async () => {
    await assertSucceeds(sendRequest(alice(), 'alice', 'bob'));
    await ageLimits('alice');
    await assertFails(sendRequest(alice(), 'alice', 'bob'));
  });

  test("refus par le seul destinataire, puis l'expéditeur ne supprime ni ne renvoie", async () => {
    await assertSucceeds(sendRequest(alice(), 'alice', 'bob'));
    await assertFails(updateDoc(requestRef(alice(), 'alice', 'bob'), { status: 'declined' }));
    await assertFails(updateDoc(requestRef(carol(), 'alice', 'bob'), { status: 'declined' }));
    await assertFails(updateDoc(requestRef(bob(), 'alice', 'bob'), { status: 'declined', fromName: 'Bob' }));
    await assertSucceeds(updateDoc(requestRef(bob(), 'alice', 'bob'), { status: 'declined' }));
    await assertFails(updateDoc(requestRef(bob(), 'alice', 'bob'), { status: 'pending' }));
    await assertFails(deleteDoc(requestRef(alice(), 'alice', 'bob')));
    await ageLimits('alice');
    await assertFails(sendRequest(alice(), 'alice', 'bob'));
    await assertSucceeds(deleteDoc(requestRef(bob(), 'alice', 'bob')));
  });

  test("« Annuler » une demande refusée la retire sans la supprimer : le renvoi reste bloqué", async () => {
    await assertSucceeds(sendRequest(alice(), 'alice', 'bob'));
    // Pas de retrait d'une demande en attente (elle se supprime), ni par le destinataire ou un tiers
    await assertFails(updateDoc(requestRef(alice(), 'alice', 'bob'), { status: 'withdrawn' }));
    await assertSucceeds(updateDoc(requestRef(bob(), 'alice', 'bob'), { status: 'declined' }));
    await assertFails(updateDoc(requestRef(bob(), 'alice', 'bob'), { status: 'withdrawn' }));
    await assertFails(updateDoc(requestRef(carol(), 'alice', 'bob'), { status: 'withdrawn' }));
    await assertFails(updateDoc(requestRef(alice(), 'alice', 'bob'), { status: 'withdrawn', expiresAt: Timestamp.now() }));
    await assertSucceeds(updateDoc(requestRef(alice(), 'alice', 'bob'), { status: 'withdrawn' }));
    await assertFails(updateDoc(requestRef(alice(), 'alice', 'bob'), { status: 'pending' }));
    await assertFails(deleteDoc(requestRef(alice(), 'alice', 'bob')));
    await ageLimits('alice');
    await assertFails(sendRequest(alice(), 'alice', 'bob'));
  });

  test("après l'échéance d'un refus, l'expéditeur renvoie ou supprime", async () => {
    for (const status of ['declined', 'withdrawn']) {
      await seed((store) => setDoc(requestRef(store, 'alice', 'bob'),
        newRequest('alice', 'bob', { status, createdAt: Timestamp.fromMillis(Date.now() - 31 * DAY_MS), expiresAt: Timestamp.fromMillis(Date.now() - 1000) })));
      await ageLimits('alice');
      await assertFails(sendRequest(carol(), 'alice', 'bob'));
      await assertFails(sendRequest(alice(), 'alice', 'bob', { status: 'declined' }));
      await assertSucceeds(sendRequest(alice(), 'alice', 'bob'));
    }
    await seed((store) => setDoc(requestRef(store, 'alice', 'bob'),
      newRequest('alice', 'bob', { status: 'declined', expiresAt: Timestamp.fromMillis(Date.now() - 1000) })));
    await assertFails(deleteDoc(requestRef(carol(), 'alice', 'bob')));
    await assertSucceeds(deleteDoc(requestRef(alice(), 'alice', 'bob')));
    // Une demande en attente échue ne se remplace pas : l'expéditeur l'annule d'abord
    await seed((store) => setDoc(requestRef(store, 'alice', 'bob'),
      newRequest('alice', 'bob', { expiresAt: Timestamp.fromMillis(Date.now() - 1000) })));
    await ageLimits('alice');
    await assertFails(sendRequest(alice(), 'alice', 'bob'));
  });

  test("l'expéditeur retire une demande en attente, pas un tiers", async () => {
    await assertSucceeds(sendRequest(alice(), 'alice', 'bob'));
    await assertFails(deleteDoc(requestRef(carol(), 'alice', 'bob')));
    await assertSucceeds(deleteDoc(requestRef(alice(), 'alice', 'bob')));
  });
});

describe('acceptation', () => {
  test('batch complet : deux fiches, demande supprimée', async () => {
    await assertSucceeds(sendRequest(alice(), 'alice', 'bob'));
    await assertSucceeds(accept(bob(), 'bob', 'alice'));
    const mine = await assertSucceeds(getDoc(friendRef(bob(), 'bob', 'alice')));
    const theirs = await assertSucceeds(getDoc(friendRef(alice(), 'alice', 'bob')));
    if (mine.data().name !== 'Alice' || theirs.data().name !== 'Bob') throw new Error('noms figés attendus');
    await assertSucceeds(getDocs(collection(alice(), 'users', 'alice', 'friends')));
    // La demande consommée a disparu : un renvoi est refusé car déjà amis
    await ageLimits('alice');
    await assertFails(sendRequest(alice(), 'alice', 'bob'));
  });

  test('acceptation qui supprime aussi la demande inverse en attente', async () => {
    await assertSucceeds(sendRequest(alice(), 'alice', 'bob'));
    await assertSucceeds(sendRequest(bob(), 'bob', 'alice'));
    await assertSucceeds(accept(bob(), 'bob', 'alice'));
    await seed(async (store) => {
      if ((await getDoc(requestRef(store, 'bob', 'alice'))).exists()) throw new Error('demande inverse restée');
    });
  });

  test('acceptation qui supprime une demande inverse déjà refusée', async () => {
    await assertSucceeds(sendRequest(bob(), 'bob', 'alice'));
    await assertSucceeds(updateDoc(requestRef(alice(), 'bob', 'alice'), { status: 'declined' }));
    await assertSucceeds(sendRequest(alice(), 'alice', 'bob'));
    await assertSucceeds(accept(bob(), 'bob', 'alice'));
  });

  test('acceptation refusée sans demande', async () => {
    await assertFails(accept(bob(), 'bob', 'alice'));
  });

  test('acceptation refusée : demande non consommée, demande déjà refusée', async () => {
    await assertSucceeds(sendRequest(alice(), 'alice', 'bob'));
    await assertFails(accept(bob(), 'bob', 'alice', { consume: false }));
    await assertSucceeds(updateDoc(requestRef(bob(), 'alice', 'bob'), { status: 'declined' }));
    await assertFails(accept(bob(), 'bob', 'alice'));
  });

  test('acceptation refusée : nom falsifié de chaque côté', async () => {
    await assertSucceeds(sendRequest(alice(), 'alice', 'bob'));
    await assertFails(accept(bob(), 'bob', 'alice', { friendName: 'Mallory' }));
    await assertFails(accept(bob(), 'bob', 'alice', { myName: 'Bobby' }));
  });

  test("acceptation refusée : une seule fiche, champ en trop, date du client", async () => {
    await assertSucceeds(sendRequest(alice(), 'alice', 'bob'));
    await assertFails(accept(bob(), 'bob', 'alice', { mirror: false }));
    const store = bob();
    const extra = writeBatch(store);
    extra.set(friendRef(store, 'bob', 'alice'), friendDoc('Alice', { bonus: 1 }));
    extra.set(friendRef(store, 'alice', 'bob'), friendDoc('Bob'));
    extra.delete(requestRef(store, 'alice', 'bob'));
    await assertFails(extra.commit());
    const clientTime = writeBatch(store);
    clientTime.set(friendRef(store, 'bob', 'alice'), friendDoc('Alice', { since: Timestamp.now() }));
    clientTime.set(friendRef(store, 'alice', 'bob'), friendDoc('Bob'));
    clientTime.delete(requestRef(store, 'alice', 'bob'));
    await assertFails(clientTime.commit());
  });

  test("acceptation refusée : l'expéditeur s'accepte lui-même, écriture chez un tiers", async () => {
    await assertSucceeds(sendRequest(alice(), 'alice', 'bob'));
    await assertFails(accept(alice(), 'alice', 'bob'));
    const store = bob();
    const third = writeBatch(store);
    third.set(friendRef(store, 'carol', 'alice'), friendDoc('Alice'));
    third.set(friendRef(store, 'alice', 'carol'), friendDoc('Carol'));
    third.delete(requestRef(store, 'alice', 'bob'));
    await assertFails(third.commit());
  });

  test('une fiche ami ne se modifie pas', async () => {
    await friends('alice', 'bob');
    await assertFails(updateDoc(friendRef(alice(), 'alice', 'bob'), { name: 'Robert' }));
  });
});

describe('retrait', () => {
  const unfriend = (store, a, b) => {
    const batch = writeBatch(store);
    batch.delete(friendRef(store, a, b));
    batch.delete(friendRef(store, b, a));
    return batch.commit();
  };

  test("retrait des deux fiches par l'un ou l'autre", async () => {
    await friends('alice', 'bob');
    await assertSucceeds(unfriend(alice(), 'alice', 'bob'));
    await friends('alice', 'bob');
    await assertSucceeds(unfriend(bob(), 'alice', 'bob'));
  });

  test('retrait et lecture refusés à un tiers', async () => {
    await friends('alice', 'bob');
    await assertSucceeds(getDoc(friendRef(bob(), 'alice', 'bob')));
    await assertFails(getDoc(friendRef(carol(), 'alice', 'bob')));
    await assertFails(getDocs(collection(carol(), 'users', 'alice', 'friends')));
    await assertFails(getDocs(collection(bob(), 'users', 'alice', 'friends')));
    await assertFails(deleteDoc(friendRef(carol(), 'alice', 'bob')));
    await assertFails(unfriend(carol(), 'alice', 'bob'));
  });
});
