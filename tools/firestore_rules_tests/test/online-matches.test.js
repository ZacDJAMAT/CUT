// Règles Firestore du combat en ligne (onlineMatches), sur l'émulateur : chaque transition autorisée et les refus clés.
// Lancement : voir ../README.md (projet demo-cut, jamais le vrai projet).
import { after, afterEach, before, describe, test } from 'node:test';
import assert from 'node:assert/strict';
import { createHash } from 'node:crypto';
import { readFileSync } from 'node:fs';
import { assertFails, assertSucceeds, initializeTestEnvironment } from '@firebase/rules-unit-testing';
import {
  Timestamp, collection, deleteDoc, doc, getDoc, getDocs, runTransaction, query, serverTimestamp, setDoc, setLogLevel, updateDoc, where,
} from 'firebase/firestore';

const CODE = 'ABC234';
const HOST_SECRET = '0123456789abcdef0123456789abcdef';
const GUEST_SECRET = 'fedcba9876543210fedcba9876543210';
const DAY_MS = 24 * 3600 * 1000;
const deck = (offset) => Array.from({ length: 12 }, (_, i) => String(offset + i + 1));
const seedHash = (code, secret) => createHash('sha256').update(`${code}:${secret}`).digest('hex');

let env;
const db = (uid) => (uid ? env.authenticatedContext(uid) : env.unauthenticatedContext()).firestore();
const host = () => db('host');
const guest = () => db('guest');
const intruder = () => db('intruder');
const matchRef = (store, code = CODE) => doc(store, 'onlineMatches', code);
const moveRef = (store, turn, seat, code = CODE) => doc(store, 'onlineMatches', code, 'turns', String(turn), 'moves', seat);

const newMatch = (overrides = {}) => ({
  seatA: 'host', nameA: 'Hôte', deckA: deck(0), rulesVersion: 1, catalogVersion: 5,
  seedHash: seedHash(CODE, HOST_SECRET), status: 'waiting', createdAt: serverTimestamp(),
  expiresAt: Timestamp.fromMillis(Date.now() + DAY_MS), ...overrides,
});
const joinFields = (uid = 'guest') => ({ seatB: uid, nameB: 'Invité', deckB: deck(100), guestSecret: GUEST_SECRET, status: 'joined' });
const revealFields = (secret = HOST_SECRET) => ({ hostSecret: secret, status: 'playing', startedAt: serverTimestamp() });
const newMove = (uid, overrides = {}) => ({
  uid, placements: [{ card: 1, room: 0, replaces: null }], moves: [], choices: {}, rushesPick: null,
  digest: '00ab34cd56ef7890', createdAt: serverTimestamp(), expiresAt: Timestamp.fromMillis(Date.now() + DAY_MS), ...overrides,
});
const uidOf = (seat) => (seat === 'A' ? 'host' : 'guest');
const storeOf = (seat) => (seat === 'A' ? host() : guest());
const ending = (endedBy, result, endTurn) => ({
  status: 'finished', endedBy, result, endedAt: serverTimestamp(), ...(endTurn === undefined ? {} : { endTurn }),
});

async function created() { await assertSucceeds(setDoc(matchRef(host()), newMatch())); }
async function joined() { await created(); await assertSucceeds(updateDoc(matchRef(guest()), joinFields())); }
async function playing() { await joined(); await assertSucceeds(updateDoc(matchRef(host()), revealFields())); }

/** Coups écrits sans les règles (préparation) : [createdAtMs] permet de vieillir un coup pour tester la réclamation. */
async function seedMoves(turns, seats = ['A', 'B'], { createdAtMs = Date.now(), digest = '00ab34cd56ef7890' } = {}) {
  await env.withSecurityRulesDisabled(async (ctx) => {
    const store = ctx.firestore();
    for (const turn of turns) {
      for (const seat of seats) {
        await setDoc(moveRef(store, turn, seat), newMove(uidOf(seat), { createdAt: Timestamp.fromMillis(createdAtMs), digest }));
      }
    }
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
afterEach(async () => { await env.clearFirestore(); });
after(async () => { await env.cleanup(); });

describe('création et lecture', () => {
  test("l'hôte crée un salon", created);

  test("création dans une transaction qui lit d'abord le code, comme l'app", async () => {
    const store = host();
    await assertSucceeds(runTransaction(store, async (tx) => {
      if ((await tx.get(matchRef(store))).exists()) throw new Error('code pris');
      tx.set(matchRef(store), newMatch());
    }));
  });

  test('création refusée : autre uid, code hors alphabet, champ en trop, date du client, deck incomplet', async () => {
    await assertFails(setDoc(matchRef(host()), newMatch({ seatA: 'someone' })));
    await assertFails(setDoc(matchRef(host(), 'ABC230'), newMatch()));
    await assertFails(setDoc(matchRef(host()), newMatch({ bonus: 1 })));
    await assertFails(setDoc(matchRef(host()), newMatch({ createdAt: Timestamp.now() })));
    await assertFails(setDoc(matchRef(host()), newMatch({ deckA: deck(0).slice(1) })));
    await assertFails(setDoc(matchRef(host()), newMatch({ status: 'playing' })));
    await assertFails(setDoc(matchRef(host()), newMatch({ expiresAt: Timestamp.fromMillis(Date.now() + 30 * DAY_MS) })));
    await assertFails(setDoc(matchRef(db(null)), newMatch()));
  });

  test("un code pris ne se recrée pas par-dessus", async () => {
    await created();
    await assertFails(setDoc(matchRef(intruder()), newMatch({ seatA: 'intruder' })));
  });

  test('code inconnu lisible par un compte, pas sans compte', async () => {
    await assertSucceeds(getDoc(matchRef(intruder(), 'ZZZ999')));
    await assertFails(getDoc(matchRef(db(null), 'ZZZ999')));
  });

  test("salon en attente lisible par tout compte, puis par ses seuls participants", async () => {
    await created();
    await assertSucceeds(getDoc(matchRef(intruder())));
    await assertSucceeds(updateDoc(matchRef(guest()), joinFields()));
    await assertFails(getDoc(matchRef(intruder())));
    await assertSucceeds(getDoc(matchRef(guest())));
    await assertSucceeds(getDoc(matchRef(host())));
  });

  test('pas de liste ni de suppression des matchs', async () => {
    await created();
    await assertFails(getDocs(collection(host(), 'onlineMatches')));
    await assertFails(deleteDoc(matchRef(host())));
  });
});

describe('recherche d\'adversaire (salons publics)', () => {
  const openQuery = (store) => query(collection(store, 'onlineMatches'), where('public', '==', true), where('status', '==', 'waiting'));

  test('un salon public se crée, et seul un salon public en attente se liste', async () => {
    await assertSucceeds(setDoc(matchRef(host()), newMatch({ public: true })));
    const found = await assertSucceeds(getDocs(openQuery(guest())));
    assert.equal(found.size, 1);
  });

  test('un salon privé n\'est pas listé, et la requête sans filtre est refusée', async () => {
    await created();
    assert.equal((await assertSucceeds(getDocs(openQuery(guest())))).size, 0);
    await assertFails(getDocs(query(collection(guest(), 'onlineMatches'), where('status', '==', 'waiting'))));
  });

  test('sans compte, pas de liste', async () => {
    await assertSucceeds(setDoc(matchRef(host()), newMatch({ public: true })));
    await assertFails(getDocs(openQuery(db(null))));
  });

  test('le champ public ne peut être que vrai', async () => {
    await assertFails(setDoc(matchRef(host()), newMatch({ public: false })));
    await assertFails(setDoc(matchRef(host()), newMatch({ public: 'oui' })));
  });

  test('un salon public se rejoint comme un autre', async () => {
    await assertSucceeds(setDoc(matchRef(host()), newMatch({ public: true })));
    await assertSucceeds(updateDoc(matchRef(guest()), joinFields()));
  });
});

describe('join et reveal', () => {
  test("l'invité rejoint dans une transaction, comme l'app", async () => {
    await created();
    const store = guest();
    await assertSucceeds(runTransaction(store, async (tx) => {
      const snapshot = await tx.get(matchRef(store));
      if (snapshot.data().status !== 'waiting') throw new Error('complet');
      tx.update(matchRef(store), joinFields());
    }));
  });

  test('join à deux : le second invité est refusé', async () => {
    await joined();
    await assertFails(updateDoc(matchRef(intruder()), joinFields('intruder')));
  });

  test("l'hôte ne rejoint pas son propre salon", async () => {
    await created();
    await assertFails(updateDoc(matchRef(host()), joinFields('host')));
  });

  test('join refusé : salon de plus de 15 minutes', async () => {
    await env.withSecurityRulesDisabled(async (ctx) => {
      await setDoc(matchRef(ctx.firestore()), newMatch({ createdAt: Timestamp.fromMillis(Date.now() - 16 * 60 * 1000) }));
    });
    await assertFails(updateDoc(matchRef(guest()), joinFields()));
  });

  test("join refusé : champ en trop, deck de l'hôte touché, secret mal formé, place prise pour un autre", async () => {
    await created();
    await assertFails(updateDoc(matchRef(guest()), { ...joinFields(), bonus: 1 }));
    await assertFails(updateDoc(matchRef(guest()), { ...joinFields(), deckA: deck(500) }));
    await assertFails(updateDoc(matchRef(guest()), { ...joinFields(), guestSecret: 'court' }));
    await assertFails(updateDoc(matchRef(guest()), joinFields('autre')));
  });

  test("reveal : seul l'hôte, avec le secret engagé", async () => {
    await joined();
    await assertFails(updateDoc(matchRef(guest()), revealFields()));
    await assertFails(updateDoc(matchRef(host()), revealFields(GUEST_SECRET)));
    await assertFails(updateDoc(matchRef(host()), { ...revealFields(), seedHash: seedHash(CODE, GUEST_SECRET) }));
    await assertSucceeds(updateDoc(matchRef(host()), revealFields()));
  });

  test('reveal refusé avant le join', async () => {
    await created();
    await assertFails(updateDoc(matchRef(host()), revealFields()));
  });
});

describe('coups', () => {
  test('chacun envoie son coup du tour 1, puis lit celui de l’adversaire', async () => {
    await playing();
    await assertSucceeds(setDoc(moveRef(host(), 1, 'A'), newMove('host')));
    await assertSucceeds(getDoc(moveRef(host(), 1, 'A')));
    await assertSucceeds(setDoc(moveRef(guest(), 1, 'B'), newMove('guest', { rushesPick: 4, choices: { 7: 'ATK' } })));
    await assertSucceeds(getDoc(moveRef(host(), 1, 'B')));
    await assertSucceeds(getDoc(moveRef(guest(), 1, 'A')));
    await assertSucceeds(setDoc(moveRef(host(), 2, 'A'), newMove('host')));
  });

  test("le coup adverse est illisible tant qu'on n'a pas envoyé le sien", async () => {
    await playing();
    await assertSucceeds(setDoc(moveRef(host(), 1, 'A'), newMove('host')));
    await assertFails(getDoc(moveRef(guest(), 1, 'A')));
    await assertFails(getDoc(moveRef(intruder(), 1, 'A')));
    // Après l'envoi du sien, le coup adverse encore absent s'écoute déjà (attente de l'app)
    await assertSucceeds(getDoc(moveRef(host(), 1, 'B')));
  });

  test('un coup ne se réécrit pas, ne se modifie pas, ne se supprime pas', async () => {
    await playing();
    await assertSucceeds(setDoc(moveRef(host(), 1, 'A'), newMove('host')));
    await assertFails(setDoc(moveRef(host(), 1, 'A'), newMove('host', { digest: 'ffffffffffffffff' })));
    await assertFails(updateDoc(moveRef(host(), 1, 'A'), { digest: 'ffffffffffffffff' }));
    await assertFails(deleteDoc(moveRef(host(), 1, 'A')));
  });

  test("coup refusé : siège de l'autre, tour suivant trop tôt, tour hors partie, champ en trop, trop d'actions", async () => {
    await playing();
    await assertFails(setDoc(moveRef(guest(), 1, 'A'), newMove('guest')));
    await assertFails(setDoc(moveRef(host(), 1, 'A'), newMove('guest')));
    await assertFails(setDoc(moveRef(host(), 2, 'A'), newMove('host')));
    await assertFails(setDoc(moveRef(host(), 7, 'A'), newMove('host')));
    await assertFails(setDoc(moveRef(host(), 1, 'A'), newMove('host', { bonus: 1 })));
    await assertFails(setDoc(moveRef(host(), 1, 'A'), newMove('host', { placements: Array(13).fill({ card: 1, room: 0 }) })));
    await assertFails(setDoc(moveRef(host(), 1, 'A'), newMove('host', { digest: 'abc' })));
    await assertFails(setDoc(moveRef(host(), 1, 'A'), newMove('host', { createdAt: Timestamp.now() })));
    await assertFails(setDoc(moveRef(intruder(), 1, 'A'), newMove('intruder')));
  });

  test('coup refusé avant le reveal et après la fin', async () => {
    await joined();
    await assertFails(setDoc(moveRef(host(), 1, 'A'), newMove('host')));
    await assertSucceeds(updateDoc(matchRef(guest()), ending('abandon', 'none')));
    await assertFails(setDoc(moveRef(host(), 1, 'A'), newMove('host')));
  });

  test('pas de liste des coups', async () => {
    await playing();
    await seedMoves([1]);
    await assertFails(getDocs(collection(host(), 'onlineMatches', CODE, 'turns', '1', 'moves')));
  });
});

describe('fins', () => {
  test("abandon : la victoire va à l'adversaire", async () => {
    await playing();
    await assertFails(updateDoc(matchRef(guest()), ending('abandon', 'B')));
    await assertFails(updateDoc(matchRef(intruder()), ending('abandon', 'A')));
    await assertSucceeds(updateDoc(matchRef(guest()), ending('abandon', 'A')));
  });

  test("l'hôte seul ferme son salon sans vainqueur", async () => {
    await created();
    await assertFails(updateDoc(matchRef(host()), ending('abandon', 'B')));
    await assertSucceeds(updateDoc(matchRef(host()), ending('abandon', 'none')));
  });

  test("avant le reveal, quitter ferme le match sans vainqueur (invité face à un hôte silencieux)", async () => {
    await joined();
    await assertFails(updateDoc(matchRef(guest()), ending('abandon', 'A')));
    await assertFails(updateDoc(matchRef(guest()), ending('abandon', 'B')));
    await assertSucceeds(updateDoc(matchRef(guest()), ending('abandon', 'none')));
  });

  test("avant le reveal, l'hôte qui quitte ne donne pas non plus la victoire", async () => {
    await joined();
    await assertFails(updateDoc(matchRef(host()), ending('abandon', 'B')));
    await assertFails(updateDoc(matchRef(intruder()), ending('abandon', 'none')));
    await assertSucceeds(updateDoc(matchRef(host()), ending('abandon', 'none')));
  });

  test("en cours de partie, quitter sans vainqueur est refusé", async () => {
    await playing();
    await assertFails(updateDoc(matchRef(host()), ending('abandon', 'none')));
  });

  test('un match fini ne change plus', async () => {
    await playing();
    await assertSucceeds(updateDoc(matchRef(guest()), ending('abandon', 'A')));
    await assertFails(updateDoc(matchRef(host()), ending('abandon', 'B')));
    await assertFails(updateDoc(matchRef(host()), { status: 'playing' }));
  });

  test('réclamation : 120 s après mon coup, sans coup adverse', async () => {
    await playing();
    await seedMoves([1]);
    await seedMoves([2], ['A'], { createdAtMs: Date.now() - 130 * 1000 });
    await assertFails(updateDoc(matchRef(host()), ending('claim', 'B', 2)));
    await assertFails(updateDoc(matchRef(guest()), ending('claim', 'B', 2)));
    await assertSucceeds(updateDoc(matchRef(host()), ending('claim', 'A', 2)));
  });

  test('réclamation trop tôt refusée', async () => {
    await playing();
    await assertSucceeds(setDoc(moveRef(host(), 1, 'A'), newMove('host')));
    await assertFails(updateDoc(matchRef(host()), ending('claim', 'A', 1)));
  });

  test("réclamation refusée si l'adversaire a joué", async () => {
    await playing();
    await seedMoves([1], ['A', 'B'], { createdAtMs: Date.now() - 300 * 1000 });
    await assertFails(updateDoc(matchRef(host()), ending('claim', 'A', 1)));
  });

  test('fin aux points : seulement avec les deux coups du tour 6', async () => {
    await playing();
    await seedMoves([1, 2, 3, 4, 5]);
    await assertFails(updateDoc(matchRef(host()), ending('score', 'A', 5)));
    await assertFails(updateDoc(matchRef(host()), ending('score', 'A', 6)));
    await seedMoves([6], ['A']);
    await assertFails(updateDoc(matchRef(host()), ending('score', 'A', 6)));
    await seedMoves([6], ['B']);
    await assertFails(updateDoc(matchRef(host()), ending('score', 'none', 6)));
    await assertFails(updateDoc(matchRef(host()), { ...ending('score', 'A', 6), bonus: 1 }));
    await assertSucceeds(updateDoc(matchRef(guest()), ending('score', 'draw', 6)));
  });

  test('coup invalide : les deux coups du tour sont là', async () => {
    await playing();
    await seedMoves([1], ['A']);
    await assertFails(updateDoc(matchRef(host()), ending('invalid', 'A', 1)));
    await seedMoves([1], ['B']);
    await assertSucceeds(updateDoc(matchRef(host()), ending('invalid', 'none', 1)));
  });

  test('désynchronisation : seulement si les empreintes diffèrent', async () => {
    await playing();
    await seedMoves([1]);
    await assertFails(updateDoc(matchRef(host()), ending('desync', 'none', 1)));
    await seedMoves([2], ['A'], { digest: '1111111111111111' });
    await seedMoves([2], ['B'], { digest: '2222222222222222' });
    await assertFails(updateDoc(matchRef(host()), ending('desync', 'A', 2)));
    await assertSucceeds(updateDoc(matchRef(guest()), ending('desync', 'none', 2)));
  });
});
