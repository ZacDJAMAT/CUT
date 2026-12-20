// Règles Firestore de l'ancre de recharge des packs (users/{uid}.packsRefillAt), sur l'émulateur.
// Lancement : voir ../README.md (projet demo-cut, jamais le vrai projet).
import { after, afterEach, before, beforeEach, describe, test } from 'node:test';
import { readFileSync } from 'node:fs';
import { assertFails, assertSucceeds, initializeTestEnvironment } from '@firebase/rules-unit-testing';
import { Timestamp, deleteField, doc, serverTimestamp, setDoc, setLogLevel, updateDoc } from 'firebase/firestore';

const MINUTE_MS = 60 * 1000;
// Rythme de PackRefill (Kotlin) : un pack toutes les 10 minutes
const INTERVAL_MS = 10 * MINUTE_MS;

let env;
const db = (uid) => env.authenticatedContext(uid, { email: `${uid}@cut.fr`, firebase: { sign_in_provider: 'password' } }).firestore();
const alice = () => db('alice');
const bob = () => db('bob');
const aliceRef = (store) => doc(store, 'users', 'alice');
const at = (ms) => Timestamp.fromMillis(ms);

/** Écritures sans les règles (préparation). */
async function seed(write) { await env.withSecurityRulesDisabled(async (ctx) => write(ctx.firestore())); }

/** Profil d'Alice, avec une ancre déjà posée si [anchorMs] est donné. */
async function seedAlice(anchorMs) {
  await seed((store) => setDoc(aliceRef(store), {
    displayName: 'Alice', email: 'alice@cut.fr', role: 'player', createdAt: Timestamp.now(),
    ...(anchorMs === undefined ? {} : { packsRefillAt: at(anchorMs) }),
  }));
}

/** Écriture comme l'app : l'ancre et updatedAt. */
const writeAnchor = (store, ms) => updateDoc(aliceRef(store), { packsRefillAt: at(ms), updatedAt: serverTimestamp() });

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

describe('ancre de recharge des packs', () => {
  test("première ancre acceptée (stock plein : 50 min dans le passé plus un intervalle)", async () => {
    await seedAlice();
    await assertSucceeds(writeAnchor(alice(), Date.now() - 4 * INTERVAL_MS));
  });

  test('avance d\'un intervalle acceptée, avance de moins de 10 minutes refusée', async () => {
    const old = Date.now() - 3 * INTERVAL_MS;
    await seedAlice(old);
    await assertFails(writeAnchor(alice(), old + INTERVAL_MS - MINUTE_MS));
    await assertFails(writeAnchor(alice(), old - INTERVAL_MS));
    await assertSucceeds(writeAnchor(alice(), old + INTERVAL_MS));
  });

  test('ancre dans le futur lointain refusée, un futur proche (horloge en avance) accepté', async () => {
    await seedAlice();
    await assertFails(writeAnchor(alice(), Date.now() + 60 * MINUTE_MS));
    await assertSucceeds(writeAnchor(alice(), Date.now() + 2 * MINUTE_MS));
  });

  test('ancre ni retirée ni d\'un autre type', async () => {
    await seedAlice(Date.now() - 3 * INTERVAL_MS);
    await assertFails(updateDoc(aliceRef(alice()), { packsRefillAt: deleteField(), updatedAt: serverTimestamp() }));
    await assertFails(updateDoc(aliceRef(alice()), { packsRefillAt: Date.now(), updatedAt: serverTimestamp() }));
  });

  test('profil créé avec une ancre refusé', async () => {
    const fields = { displayName: 'Alice', email: 'alice@cut.fr', authMethod: 'email', role: 'player', createdAt: serverTimestamp(), updatedAt: serverTimestamp() };
    await assertFails(setDoc(aliceRef(alice()), { ...fields, packsRefillAt: at(Date.now() - INTERVAL_MS) }));
    await assertSucceeds(setDoc(aliceRef(alice()), fields));
  });

  test('pseudo modifiable avec une ancre future préexistante', async () => {
    await seedAlice(Date.now() + 30 * MINUTE_MS);
    await assertSucceeds(updateDoc(aliceRef(alice()), { displayName: 'Alicia', updatedAt: serverTimestamp() }));
  });

  test("l'ancre d'un autre compte est refusée", async () => {
    await seedAlice();
    await assertFails(writeAnchor(bob(), Date.now() - 4 * INTERVAL_MS));
  });
});
