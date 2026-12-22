// Règles Firestore du Clap! et de la mise (salons publics) : plafonds, Clap! sans acceptation, bonus du dernier tour (endTurn),
// reçus de mise payés d'avance puis réglés une seule fois. Lancement : voir ../README.md (projet demo-cut, jamais le vrai projet).
import { after, afterEach, before, describe, test } from 'node:test';
import assert from 'node:assert/strict';
import { createHash } from 'node:crypto';
import { readFileSync } from 'node:fs';
import { assertFails, assertSucceeds, initializeTestEnvironment } from '@firebase/rules-unit-testing';
import {
  Timestamp, collection, deleteDoc, doc, getDoc, getDocs, query, serverTimestamp, setDoc, setLogLevel, updateDoc, where,
  writeBatch,
} from 'firebase/firestore';

const CODE = 'ABC234';
const HOST_SECRET = '0123456789abcdef0123456789abcdef';
const GUEST_SECRET = 'fedcba9876543210fedcba9876543210';
const DAY_MS = 24 * 3600 * 1000;
const deck = (offset) => Array.from({ length: 12 }, (_, i) => String(offset + i + 1));
const seedHash = (code, secret) => createHash('sha256').update(`${code}:${secret}`).digest('hex');

let env;
const db = (uid) => env.authenticatedContext(uid).firestore();
const host = () => db('host');
const guest = () => db('guest');
const intruder = () => db('intruder');
const matchRef = (store, code = CODE) => doc(store, 'onlineMatches', code);
const moveRef = (store, turn, seat, code = CODE) => doc(store, 'onlineMatches', code, 'turns', String(turn), 'moves', seat);
const userRef = (store, uid) => doc(store, 'users', uid);
const stakeRef = (store, uid, code = CODE) => doc(store, 'users', uid, 'stakes', code);
const uidOf = (seat) => (seat === 'A' ? 'host' : 'guest');

const newMatch = (overrides = {}) => ({
  seatA: 'host', nameA: 'Hôte', deckA: deck(0), rulesVersion: 5, catalogVersion: 5,
  seedHash: seedHash(CODE, HOST_SECRET), status: 'waiting', createdAt: serverTimestamp(),
  expiresAt: Timestamp.fromMillis(Date.now() + DAY_MS), public: true, capA: 200, ...overrides,
});
const joinFields = (overrides = {}) => ({
  seatB: 'guest', nameB: 'Invité', deckB: deck(100), guestSecret: GUEST_SECRET, status: 'joined', capB: 200, ...overrides,
});
const revealFields = () => ({ hostSecret: HOST_SECRET, status: 'playing', startedAt: serverTimestamp() });
const newMove = (uid) => ({
  uid, placements: [], moves: [], choices: {}, rushesPick: null, digest: '00ab34cd56ef7890',
  createdAt: serverTimestamp(), expiresAt: Timestamp.fromMillis(Date.now() + DAY_MS),
});
const ending = (endedBy, result, endTurn) => ({
  status: 'finished', endedBy, result, endedAt: serverTimestamp(), ...(endTurn === undefined ? {} : { endTurn }),
});
/** [fields] sans la clé [key]. */
const omit = (fields, key) => Object.fromEntries(Object.entries(fields).filter(([k]) => k !== key));
const receipt = (paid, settled) => ({ paid, settled, updatedAt: serverTimestamp() });

/** Profils écrits sans les règles : [billets] de chaque joueur. */
async function seedUsers(billets = { host: 500, guest: 500 }) {
  await env.withSecurityRulesDisabled(async (ctx) => {
    for (const [uid, amount] of Object.entries(billets)) {
      await setDoc(userRef(ctx.firestore(), uid), { displayName: uid === 'host' ? 'Hôte' : 'Invité', role: 'player', billets: amount });
    }
  });
}

/** Match écrit sans les règles, dans l'état voulu. */
async function seedMatch(fields) {
  await env.withSecurityRulesDisabled(async (ctx) => {
    await setDoc(matchRef(ctx.firestore()), {
      ...newMatch({ createdAt: Timestamp.now() }), ...joinFields(), hostSecret: HOST_SECRET, status: 'playing',
      startedAt: Timestamp.now(), ...fields,
    });
  });
}

async function seedMoves(turns, seats = ['A', 'B']) {
  await env.withSecurityRulesDisabled(async (ctx) => {
    for (const turn of turns) {
      for (const seat of seats) {
        await setDoc(moveRef(ctx.firestore(), turn, seat), { ...newMove(uidOf(seat)), createdAt: Timestamp.now() });
      }
    }
  });
}

async function seedReceipt(uid, paid, settled = false) {
  await env.withSecurityRulesDisabled(async (ctx) => {
    await setDoc(stakeRef(ctx.firestore(), uid), { paid, settled, updatedAt: Timestamp.now() });
  });
}

async function billets(uid) {
  let value;
  await env.withSecurityRulesDisabled(async (ctx) => { value = (await getDoc(userRef(ctx.firestore(), uid))).data().billets; });
  return value;
}

/** Écrit le reçu et le nouveau solde ensemble, comme l'app (une transaction). */
function stakeWrite(store, uid, paid, settled, newBalance) {
  const batch = writeBatch(store);
  batch.set(stakeRef(store, uid), receipt(paid, settled));
  batch.update(userRef(store, uid), { billets: newBalance, updatedAt: serverTimestamp() });
  return batch.commit();
}

/** Coup de [seat] au tour [turn]. */
function playMove(seat, turn) {
  const store = seat === 'A' ? host() : guest();
  return setDoc(moveRef(store, turn, seat), newMove(uidOf(seat)));
}

before(async () => {
  setLogLevel('silent');
  const [hostName, port] = (process.env.FIRESTORE_EMULATOR_HOST ?? '127.0.0.1:8085').split(':');
  env = await initializeTestEnvironment({
    projectId: 'demo-cut',
    firestore: { rules: readFileSync(new URL('../../../firestore.rules', import.meta.url), 'utf8'), host: hostName, port: Number(port) },
  });
});
afterEach(async () => { await env.clearFirestore(); });
after(async () => { await env.cleanup(); });

describe('plafonds de mise', () => {
  test('un salon public misé se crée avec un plafond couvert par le solde, puis se rejoint et commence', async () => {
    await seedUsers({ host: 160, guest: 60 });
    await assertSucceeds(setDoc(matchRef(host()), newMatch({ capA: 150 })));
    await assertSucceeds(updateDoc(matchRef(guest()), joinFields({ capB: 50 })));
    await assertSucceeds(updateDoc(matchRef(host()), revealFields()));
  });

  test('plafond refusé : au-delà du solde, hors des paliers, sur un salon privé, sans profil', async () => {
    await seedUsers({ host: 120 });
    await assertSucceeds(setDoc(matchRef(host()), newMatch({ capA: 100 })));
    await env.clearFirestore();
    await seedUsers({ host: 120 });
    await assertFails(setDoc(matchRef(host()), newMatch({ capA: 150 })));
    await assertFails(setDoc(matchRef(host()), newMatch({ capA: 200 })));
    await assertFails(setDoc(matchRef(host()), newMatch({ capA: 75 })));
    await assertFails(setDoc(matchRef(host()), omit(newMatch({ capA: 50 }), 'public')));
    await assertFails(setDoc(matchRef(intruder()), newMatch({ seatA: 'intruder', capA: 50 })));
  });

  test("join d'un salon misé : plafond obligatoire, borné par le solde ; jamais sur un salon sans mise", async () => {
    await seedUsers({ host: 500, guest: 80 });
    await assertSucceeds(setDoc(matchRef(host()), newMatch()));
    await assertFails(updateDoc(matchRef(guest()), omit(joinFields(), 'capB')));
    await assertFails(updateDoc(matchRef(guest()), joinFields({ capB: 100 })));
    await assertFails(updateDoc(matchRef(guest()), joinFields({ capB: 75 })));
    await assertSucceeds(updateDoc(matchRef(guest()), joinFields({ capB: 50 })));
  });

  test("un salon public sans plafond (ancienne version de l'app) se rejoint sans plafond", async () => {
    await assertSucceeds(setDoc(matchRef(host()), omit(newMatch(), 'capA')));
    await assertFails(updateDoc(matchRef(guest()), joinFields()));
    await assertSucceeds(updateDoc(matchRef(guest()), omit(joinFields(), 'capB')));
  });
});

describe('Clap!', () => {
  test("l'hôte Clape au tour 1, une seule fois", async () => {
    await seedMatch();
    await assertSucceeds(updateDoc(matchRef(host()), { clapA: 1 }));
    await assertFails(updateDoc(matchRef(host()), { clapA: 2 }));
  });

  test('les deux joueurs Clapent si le plafond le permet (150 chacun), sans rien accepter', async () => {
    await seedMatch({ capA: 150, capB: 150 });
    await seedMoves([1]);
    await assertSucceeds(updateDoc(matchRef(host()), { clapA: 2 }));
    await assertSucceeds(updateDoc(matchRef(guest()), { clapB: 2 }));
  });

  test('plafond de la partie : 50 interdit tout Clap!, 100 un seul', async () => {
    await seedMatch({ capB: 50 });
    await assertFails(updateDoc(matchRef(host()), { clapA: 1 }));
    await env.clearFirestore();
    await seedMatch({ capA: 100 });
    await assertSucceeds(updateDoc(matchRef(host()), { clapA: 1 }));
    await assertFails(updateDoc(matchRef(guest()), { clapB: 1 }));
  });

  test('Clap! refusé : mon coup du tour déjà parti, tour pas encore ouvert, après le tour 5, autre camp, intrus', async () => {
    await seedMatch();
    await seedMoves([1], ['A']);
    await assertFails(updateDoc(matchRef(host()), { clapA: 1 }));
    await assertFails(updateDoc(matchRef(host()), { clapA: 2 }));
    await assertSucceeds(updateDoc(matchRef(guest()), { clapB: 1 }));
    await env.clearFirestore();
    await seedMatch();
    await seedMoves([1, 2, 3, 4, 5]);
    await assertFails(updateDoc(matchRef(host()), { clapA: 6 }));
    await assertFails(updateDoc(matchRef(host()), { clapB: 6 }));
    await assertFails(updateDoc(matchRef(intruder()), { clapA: 6 }));
  });

  test('Clap! refusé : match privé, partie pas commencée ou finie, champ en plus', async () => {
    await seedMatch({ public: false });
    await assertFails(updateDoc(matchRef(host()), { clapA: 1 }));
    await env.clearFirestore();
    await seedMatch({ status: 'joined' });
    await assertFails(updateDoc(matchRef(host()), { clapA: 1 }));
    await env.clearFirestore();
    await seedMatch({ status: 'finished', endedBy: 'abandon', result: 'A' });
    await assertFails(updateDoc(matchRef(host()), { clapA: 1 }));
    await env.clearFirestore();
    await seedMatch();
    await assertFails(updateDoc(matchRef(host()), { clapA: 1, acceptedA: true }));
  });
});

describe("plus d'acceptation : un Clap! adverse ne bloque aucun coup", () => {
  test('le coup du tour suivant le Clap! adverse part seul, sans écrire dans le match', async () => {
    await seedMatch({ clapA: 1 });
    await seedMoves([1]);
    await assertSucceeds(playMove('B', 2));
    await assertSucceeds(playMove('A', 2));
  });

  test("écrire un champ d'acceptation est refusé", async () => {
    await seedMatch({ clapA: 1 });
    await assertFails(updateDoc(matchRef(guest()), { acceptedA: true }));
    await assertFails(updateDoc(matchRef(host()), { acceptedA: true }));
  });
});

describe('reçus de mise', () => {
  test("payer d'avance la mise de base : reçu et solde ensemble", async () => {
    await seedUsers();
    await seedMatch();
    await assertSucceeds(stakeWrite(host(), 'host', 50, false, 450));
    assert.equal(await billets('host'), 450);
    await assertSucceeds(getDoc(stakeRef(host(), 'host')));
    await assertFails(getDoc(stakeRef(guest(), 'host')));
  });

  test('paiement refusé : solde qui ne suit pas, plus que l’engagé, reçu seul, solde insuffisant, intrus', async () => {
    await seedUsers({ host: 500, guest: 30 });
    await seedMatch();
    await assertFails(stakeWrite(host(), 'host', 50, false, 480));
    await assertFails(stakeWrite(host(), 'host', 100, false, 400));
    await assertFails(stakeWrite(host(), 'host', 200, false, 300));
    await assertFails(setDoc(stakeRef(host(), 'host'), receipt(50, false)));
    await assertFails(stakeWrite(guest(), 'guest', 50, false, -20));
    await assertFails(stakeWrite(guest(), 'host', 50, false, 450));
  });

  test('un Clap! (même adverse) monte ce que chacun paie d’avance : 100 après un Clap!, 150 après deux, jamais le bonus', async () => {
    await seedUsers();
    await seedMatch({ clapA: 1 });
    await seedReceipt('host', 50);
    await seedReceipt('guest', 50);
    await assertSucceeds(stakeWrite(host(), 'host', 100, false, 450));
    await assertSucceeds(stakeWrite(guest(), 'guest', 100, false, 450));
    await assertFails(stakeWrite(host(), 'host', 150, false, 400));
    await env.withSecurityRulesDisabled(async (ctx) => { await updateDoc(matchRef(ctx.firestore()), { clapB: 2 }); });
    await assertSucceeds(stakeWrite(host(), 'host', 150, false, 400));
    await assertFails(stakeWrite(guest(), 'guest', 200, false, 350));
  });

  test('paiement refusé hors partie (salon, match fini) et sur un match sans mise', async () => {
    await seedUsers();
    await seedMatch({ status: 'joined' });
    await assertFails(stakeWrite(host(), 'host', 50, false, 450));
    await env.clearFirestore();
    await seedUsers();
    await seedMatch({ public: false });
    await assertFails(stakeWrite(host(), 'host', 50, false, 450));
  });

  test('victoire au dernier tour : je récupère ma mise et gagne la mise finale, bonus compris (Clap! : 150)', async () => {
    await seedUsers({ host: 400, guest: 400 });
    await seedMatch({ clapA: 1, status: 'finished', endedBy: 'score', result: 'A', endTurn: 6 });
    await seedReceipt('host', 100);
    await assertFails(stakeWrite(host(), 'host', 100, true, 600));
    await assertSucceeds(stakeWrite(host(), 'host', 100, true, 650));
    await seedReceipt('guest', 100);
    await assertFails(stakeWrite(guest(), 'guest', 100, true, 400));
    await assertSucceeds(stakeWrite(guest(), 'guest', 100, true, 350));
  });

  test('victoire sans Clap! au dernier tour : 100 en jeu (50 payés d’avance, 50 de bonus)', async () => {
    await seedUsers({ host: 450, guest: 450 });
    await seedMatch({ status: 'finished', endedBy: 'score', result: 'A', endTurn: 6 });
    await seedReceipt('host', 50);
    await seedReceipt('guest', 50);
    await assertSucceeds(stakeWrite(host(), 'host', 50, true, 600));
    await assertSucceeds(stakeWrite(guest(), 'guest', 50, true, 400));
  });

  test('deux Clap! et dernier tour : 200 chacun, 400 en tout', async () => {
    await seedUsers({ host: 350, guest: 350 });
    await seedMatch({ clapA: 1, clapB: 2, status: 'finished', endedBy: 'score', result: 'B', endTurn: 6 });
    await seedReceipt('host', 150);
    await seedReceipt('guest', 150);
    await assertSucceeds(stakeWrite(guest(), 'guest', 150, true, 700));
    await assertSucceeds(stakeWrite(host(), 'host', 150, true, 300));
  });

  test('le bonus reste dans le plafond de la partie (50 ou 100)', async () => {
    await seedUsers({ host: 450, guest: 450 });
    await seedMatch({ capA: 50, status: 'finished', endedBy: 'score', result: 'A', endTurn: 6 });
    await seedReceipt('host', 50);
    await assertSucceeds(stakeWrite(host(), 'host', 50, true, 550));
    await env.clearFirestore();
    await seedUsers({ host: 400, guest: 400 });
    await seedMatch({ capA: 100, clapA: 1, status: 'finished', endedBy: 'score', result: 'A', endTurn: 6 });
    await seedReceipt('host', 100);
    await assertSucceeds(stakeWrite(host(), 'host', 100, true, 600));
  });

  test('réclamation au tour 6 : bonus dû ; avant : mise sans bonus', async () => {
    await seedUsers({ host: 450, guest: 450 });
    await seedMatch({ status: 'finished', endedBy: 'claim', result: 'A', endTurn: 6 });
    await seedReceipt('host', 50);
    await assertSucceeds(stakeWrite(host(), 'host', 50, true, 600));
    await env.clearFirestore();
    await seedUsers({ host: 450, guest: 450 });
    await seedMatch({ status: 'finished', endedBy: 'claim', result: 'A', endTurn: 5 });
    await seedReceipt('host', 50);
    await assertSucceeds(stakeWrite(host(), 'host', 50, true, 550));
  });

  test("abandon : la mise montée par le Clap! est perdue ; le bonus seulement si l'abandon est au tour 6", async () => {
    await seedUsers({ host: 400, guest: 400 });
    await seedMatch({ clapA: 1, status: 'finished', endedBy: 'abandon', result: 'A', endTurn: 5 });
    await seedReceipt('host', 100);
    await assertSucceeds(stakeWrite(host(), 'host', 100, true, 600));
    await seedReceipt('guest', 100);
    await assertSucceeds(stakeWrite(guest(), 'guest', 100, true, 400));
    await env.clearFirestore();
    await seedUsers({ host: 400, guest: 400 });
    await seedMatch({ clapA: 1, status: 'finished', endedBy: 'abandon', result: 'A', endTurn: 6 });
    await seedReceipt('host', 100);
    await assertSucceeds(stakeWrite(host(), 'host', 100, true, 650));
    await seedReceipt('guest', 100);
    await assertSucceeds(stakeWrite(guest(), 'guest', 100, true, 350));
  });

  test('fin sans vainqueur ou égalité : mise rendue', async () => {
    await seedUsers({ host: 450, guest: 450 });
    await seedMatch({ status: 'finished', endedBy: 'score', result: 'draw', endTurn: 6 });
    await seedReceipt('host', 50);
    await assertFails(stakeWrite(host(), 'host', 50, true, 450));
    await assertSucceeds(stakeWrite(host(), 'host', 50, true, 500));
  });

  test('défaite sans paiement d’avance (app tuée) : la perte est prélevée au règlement', async () => {
    await seedUsers({ host: 450, guest: 500 });
    await seedMatch({ status: 'finished', endedBy: 'claim', result: 'A', endTurn: 3 });
    await assertSucceeds(stakeWrite(guest(), 'guest', 0, true, 450));
  });

  test('réglé une seule fois : ni second règlement, ni retour en arrière, ni suppression', async () => {
    await seedUsers({ host: 400, guest: 450 });
    await seedMatch({ status: 'finished', endedBy: 'abandon', result: 'A', endTurn: 5 });
    await seedReceipt('host', 50);
    await assertSucceeds(stakeWrite(host(), 'host', 50, true, 500));
    await assertFails(stakeWrite(host(), 'host', 50, true, 600));
    await assertFails(stakeWrite(host(), 'host', 50, false, 500));
    await assertFails(deleteDoc(stakeRef(host(), 'host')));
  });

  test('règlement refusé pendant la partie, et pour un match disparu (reçu laissé tel quel)', async () => {
    await seedUsers({ host: 450, guest: 450 });
    await seedMatch();
    await seedReceipt('host', 50);
    await assertFails(stakeWrite(host(), 'host', 50, true, 500));
    await env.withSecurityRulesDisabled(async (ctx) => { await deleteDoc(matchRef(ctx.firestore())); });
    await assertFails(stakeWrite(host(), 'host', 50, true, 500));
    await assertFails(stakeWrite(host(), 'host', 50, true, 450));
  });

  test('match expiré sans fin : remboursement', async () => {
    await seedUsers({ host: 450, guest: 450 });
    await seedMatch({ expiresAt: Timestamp.fromMillis(Date.now() - 1000) });
    await seedReceipt('host', 50);
    await assertSucceeds(stakeWrite(host(), 'host', 50, true, 500));
  });

  test('mes reçus non réglés se listent, pas ceux des autres', async () => {
    await seedReceipt('host', 50);
    await assertSucceeds(getDocs(query(collection(host(), 'users', 'host', 'stakes'), where('settled', '==', false))));
    await assertFails(getDocs(collection(guest(), 'users', 'host', 'stakes')));
  });

  test('un reçu se supprime seulement avec le compte (profil effacé)', async () => {
    await seedUsers();
    await seedReceipt('host', 50, true);
    await assertFails(deleteDoc(stakeRef(host(), 'host')));
    await env.withSecurityRulesDisabled(async (ctx) => { await deleteDoc(userRef(ctx.firestore(), 'host')); });
    await assertSucceeds(deleteDoc(stakeRef(host(), 'host')));
  });
});

describe('fins calculées d\'un match misé (concession seulement)', () => {
  const MIN = 60 * 1000;
  async function seedSix(fields) {
    await seedMatch(fields);
    await seedMoves([1, 2, 3, 4, 5]);
    await env.withSecurityRulesDisabled(async (ctx) => {
      for (const seat of ['A', 'B']) {
        await setDoc(moveRef(ctx.firestore(), 6, seat), { ...newMove(uidOf(seat)), createdAt: Timestamp.fromMillis(Date.now() - 10 * MIN) });
      }
    });
  }

  test('victoire aux points en sa faveur refusée à tout moment (même 10 min après les coups du tour 6)', async () => {
    await seedSix();
    await assertFails(updateDoc(matchRef(host()), ending('score', 'A', 6)));
    await assertFails(updateDoc(matchRef(guest()), ending('score', 'B', 6)));
  });

  test('concession et égalité acceptées tout de suite', async () => {
    await seedSix();
    await assertSucceeds(updateDoc(matchRef(guest()), ending('score', 'A', 6)));
    await env.clearFirestore();
    await seedSix();
    await assertSucceeds(updateDoc(matchRef(host()), ending('score', 'B', 6)));
    await env.clearFirestore();
    await seedSix();
    await assertSucceeds(updateDoc(matchRef(guest()), ending('score', 'draw', 6)));
  });

  test('concession puis règlement : gain du vainqueur, perte du perdant', async () => {
    await seedUsers({ host: 450, guest: 450 });
    await seedSix();
    await seedReceipt('host', 50);
    await seedReceipt('guest', 50);
    await assertSucceeds(updateDoc(matchRef(guest()), ending('score', 'A', 6)));
    await assertSucceeds(stakeWrite(host(), 'host', 50, true, 600));
    await assertSucceeds(stakeWrite(guest(), 'guest', 50, true, 400));
  });

  test('vainqueur sans reçu (paiement du lancement raté) : réglé quand même après la concession', async () => {
    await seedUsers({ host: 500, guest: 450 });
    await seedSix();
    await assertSucceeds(updateDoc(matchRef(guest()), ending('score', 'A', 6)));
    await assertFails(stakeWrite(host(), 'host', 0, true, 650));
    await assertSucceeds(stakeWrite(host(), 'host', 0, true, 600));
  });

  test('perdant disparu : le match reste en cours, puis remboursement après expiration', async () => {
    await seedUsers({ host: 450, guest: 450 });
    await seedSix({ expiresAt: Timestamp.fromMillis(Date.now() - 1000) });
    await seedReceipt('host', 50);
    await assertFails(updateDoc(matchRef(host()), ending('score', 'A', 6)));
    await assertFails(stakeWrite(host(), 'host', 50, true, 550));
    await assertSucceeds(stakeWrite(host(), 'host', 50, true, 500));
  });

  test('coup invalide d\'un match misé : seulement sans vainqueur, quel que soit l\'auteur', async () => {
    await seedMatch();
    await seedMoves([1, 2]);
    await assertFails(updateDoc(matchRef(guest()), ending('invalid', 'B', 2)));
    await assertFails(updateDoc(matchRef(host()), ending('invalid', 'B', 2)));
    await assertFails(updateDoc(matchRef(guest()), ending('invalid', 'A', 2)));
    await assertSucceeds(updateDoc(matchRef(host()), ending('invalid', 'none', 2)));
  });

  test('coup invalide puis coup t+1 adverse : la partie déjà fermée en none, la réclamation après 120 s est refusée', async () => {
    const third = async () => env.withSecurityRulesDisabled(async (ctx) => {
      await setDoc(moveRef(ctx.firestore(), 3, 'B'), { ...newMove(uidOf('B')), createdAt: Timestamp.fromMillis(Date.now() - 3 * MIN) });
    });
    await seedMatch();
    await seedMoves([1, 2]);
    await assertSucceeds(updateDoc(matchRef(host()), ending('invalid', 'none', 2)));
    await third();
    await assertFails(updateDoc(matchRef(guest()), ending('claim', 'B', 3)));
    // Contrôle : sans la fermeture, cette même réclamation passerait
    await env.clearFirestore();
    await seedMatch();
    await seedMoves([1, 2]);
    await third();
    await assertSucceeds(updateDoc(matchRef(guest()), ending('claim', 'B', 3)));
  });

  test('match privé : fins calculées inchangées (vainqueur immédiat, coup invalide gagné)', async () => {
    await seedMatch({ public: false });
    await seedMoves([1]);
    await assertSucceeds(updateDoc(matchRef(guest()), ending('invalid', 'B', 1)));
    await env.clearFirestore();
    await seedMatch({ public: false });
    await seedMoves([1, 2, 3, 4, 5, 6]);
    await assertSucceeds(updateDoc(matchRef(host()), ending('score', 'A', 6)));
  });
});

describe("abandon d'un match misé : endTurn dit si le dernier tour est ouvert", () => {
  test('avant le tour 6 : endTurn 5 accepté, 6 refusé, absent refusé', async () => {
    await seedMatch();
    await seedMoves([1, 2, 3, 4]);
    await assertFails(updateDoc(matchRef(host()), ending('abandon', 'B', 6)));
    await assertFails(updateDoc(matchRef(host()), ending('abandon', 'B')));
    await assertFails(updateDoc(matchRef(host()), ending('abandon', 'B', 7)));
    await assertSucceeds(updateDoc(matchRef(host()), ending('abandon', 'B', 5)));
  });

  test('tour 6 ouvert (les deux coups du tour 5) : endTurn 6 accepté, 5 refusé', async () => {
    await seedMatch();
    await seedMoves([1, 2, 3, 4, 5]);
    await assertFails(updateDoc(matchRef(guest()), ending('abandon', 'A', 5)));
    await assertFails(updateDoc(matchRef(guest()), ending('abandon', 'A', 3)));
    await assertSucceeds(updateDoc(matchRef(guest()), ending('abandon', 'A', 6)));
  });

  test("un seul coup du tour 5 : le dernier tour n'est pas ouvert", async () => {
    await seedMatch();
    await seedMoves([1, 2, 3, 4]);
    await seedMoves([5], ['A']);
    await assertFails(updateDoc(matchRef(host()), ending('abandon', 'B', 6)));
    await assertSucceeds(updateDoc(matchRef(host()), ending('abandon', 'B', 5)));
  });

  test("match non misé : abandon inchangé, sans endTurn", async () => {
    await seedMatch({ public: false });
    await assertFails(updateDoc(matchRef(host()), ending('abandon', 'B', 5)));
    await assertSucceeds(updateDoc(matchRef(host()), ending('abandon', 'B')));
  });

  test('salon pas encore lancé : fermé sans vainqueur et sans endTurn', async () => {
    await seedMatch({ status: 'joined' });
    await assertSucceeds(updateDoc(matchRef(host()), ending('abandon', 'none')));
  });

  test("abandon : le perdant désigné est l'auteur (pas de victoire pour soi)", async () => {
    await seedMatch();
    await assertFails(updateDoc(matchRef(host()), ending('abandon', 'A', 5)));
  });
});
