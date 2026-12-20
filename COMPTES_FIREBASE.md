# 🔐 Comptes CUT : configuration Firebase

Les comptes (compte CUT par e-mail, connexion Google, profil, rôles, collection retrouvée sur tous les appareils) reposent sur **Firebase**, projet **`cut-app-11744`**.

Sans configuration, l'app compile et se lance quand même : elle reste en **mode invité** (l'onglet Profil affiche « Comptes indisponibles dans cette build »). Les étapes ci-dessous ne servent qu'à activer les comptes sur ton poste.

---

## 1. Obtenir l'accès au projet Firebase

Demande à un propriétaire du projet de t'ajouter :
[Console Firebase](https://console.firebase.google.com/project/cut-app-11744/settings/iam) → **Paramètres du projet** → **Utilisateurs et autorisations** → **Ajouter un membre** (rôle *Éditeur* suffit).

## 2. Récupérer `google-services.json`

1. Ouvre la [console Firebase](https://console.firebase.google.com/project/cut-app-11744/settings/general) → **Paramètres du projet** → onglet **Général**.
2. Dans **Vos applications**, sélectionne l'app Android **`com.saturne.cut`**.
3. Clique **google-services.json** pour le télécharger.
4. Place-le dans le dossier **`app/`** du projet : `app/google-services.json`.

> ⚠️ Ce fichier est ignoré par git (`.gitignore`) : **ne le commite jamais**.

## 3. Enregistrer l'empreinte de ta clé debug (connexion Google)

La connexion Google n'accepte que les APK signés par une clé connue de Firebase. Chaque poste a sa propre clé debug (`~/.android/debug.keystore`), donc **chacun doit ajouter la sienne**.

1. Affiche tes empreintes SHA-1 et SHA-256 :
   ```bash
   ./gradlew signingReport
   ```
   (variante `debug` de `:app`). Ou avec `keytool` :
   ```bash
   keytool -J-Duser.language=en -list -v -keystore ~/.android/debug.keystore -alias androiddebugkey -storepass android
   ```
   > Le `-J-Duser.language=en` évite un plantage de `keytool` sur les systèmes en français.
2. Dans la console : **Paramètres du projet** → **Général** → app `com.saturne.cut` → **Ajouter une empreinte**, puis colle la **SHA-1**, et recommence pour la **SHA-256**.
3. Retélécharge `google-services.json` (étape 2) pour avoir la version à jour.

La release est signée avec la clé debug : rien de plus à faire pour elle.

## 4. Lancer

Synchronise Gradle (icône éléphant) puis lance l'app. L'onglet **Connexion** propose :
- **Se connecter / Créer un compte** avec un e-mail et un mot de passe (compte CUT) ;
- **Continuer avec Google**.

Ce sont **deux comptes distincts** : une même adresse peut avoir un compte CUT et un compte Google, chacun avec sa propre collection.

La collection obtenue en invité est ajoutée au compte à la première connexion. À la déconnexion, l'appareil repasse en invité avec une collection vide ; elle revient à la reconnexion.

---

## Rôles

| Rôle | Accès |
|---|---|
| **Joueur** | Jeu normal (rôle par défaut à l'inscription) |
| **Testeur** | + onglet **Tests DEV** et outils de debug du combat, même en release |
| **Admin** | + écran **Profil → Gérer les rôles** pour changer le rôle des autres |

Une build **debug** a toujours les outils de dev, quel que soit le rôle.

Pour devenir testeur ou admin : demande à un admin de changer ton rôle depuis **Profil → Gérer les rôles**. Un admin ne peut pas changer son propre rôle.

## Monnaie du compte

Le portefeuille est porté par le profil `users/{uid}` : `billets` (monnaie courante, mise des parties en ligne) et `statuettes` (monnaie rare, achat des packs). Entiers de 0 à 999 999, absents = 0. Ils changent par **incrément** (`FieldValue.increment`), jamais par réécriture : deux appareils ne s'écrasent pas. Les gains et dépenses passent tous par `WalletRepository.credit` / `spend`. Sans compte (build sans Firebase), le portefeuille est celui de l'appareil (`WalletPrefs`). L'en-tête commun (`CurrencyHeader`) les affiche sur tous les menus, hors partie et ouverture de pack.

**Redéploie les règles** : elles bornent les soldes et interdisent un profil créé avec un solde. Les soldes restent écrits par l'app (comme la collection) : ils ne sont pas à l'abri d'un client modifié, une validation côté serveur sera nécessaire si la monnaie mène à du PvP classé.

## Recharge des packs

Les packs ordinaires se rechargent : **1 pack toutes les 10 minutes, 5 au plus** (stock plein en 50 minutes), source unique `PackRefill`. Le stock n'est pas stocké : il se déduit d'une date, l'ancre `packsRefillAt` (Timestamp) du profil `users/{uid}`. Chaque intervalle écoulé depuis l'ancre vaut un pack, chaque pack ouvert l'avance de 10 minutes ; absente, le stock est plein (joueurs existants compris). Testeurs et admins ouvrent sans limite (`Access.unlimitedPacks`), les packs de bienvenue du tutoriel sont hors stock, le simulateur n'en dépend pas. Sans compte, l'ancre est celle de l'appareil (`PackRefillPrefs`) et n'est pas reprise par un compte à la connexion. L'appareil retient aussi la dernière ancre de chaque compte : l'app prend la plus récente entre elle et celle du profil, si bien qu'une écriture refusée par le serveur ne rend pas le pack et qu'un profil illisible (hors ligne) n'empêche pas de jouer. Un sachet préparé mais pas coupé est retiré si le stock tombe à zéro ou si le compte change. Tout passe par `PackStockRepository`.

**Redéploie les règles** : l'ancre n'avance que par pas d'au moins 10 minutes, jamais plus de 10 minutes dans le futur, n'est jamais retirée ni posée à la création du profil. Comme la monnaie, elle est écrite par l'app : un client modifié peut ouvrir des packs sans l'écrire.

## Règles de sécurité Firestore

Les règles sont versionnées dans [`firestore.rules`](firestore.rules). Après une modification, déploie-les (CLI Firebase installée et connectée) :

```bash
npm install -g firebase-tools
firebase login
firebase deploy --only firestore:rules --project cut-app-11744
```

Sans redéploiement, l'app parle toujours aux anciennes règles : une écriture refusée apparaît dans logcat sous `PERMISSION_DENIED`.

**Amis et invitations** : les règles des collections `friendRequests` et `gameInvites` (et des sous-collections `users/{uid}/friends` et `users/{uid}/social`) font partie de `firestore.rules`. Redéploie-les avec la commande ci-dessus avant d'utiliser les amis ou les invitations au combat en ligne, sinon chaque écriture est refusée. Même chose pour la présence (`presence/{uid}`) et le bilan des duels (`users/{uid}/duels/{ami}`), ajoutés aux mêmes règles : sans redéploiement, l'app reste utilisable mais ne montre ni point vert ni statistiques.

## Politiques TTL (suppression automatique)

Facultatives, et **non créées** : Firestore exige la facturation (forfait Blaze) pour les politiques TTL, et le projet reste au forfait gratuit. Sans elles, rien ne casse dans l'app (les documents périmés sont ignorés ou masqués), mais ils restent stockés. Une demande d'ami refusée ne bloque pas le renvoi au-delà de son échéance : les règles laissent alors l'expéditeur la remplacer ou la supprimer. Si la facturation est un jour activée, elles se créent dans la console (**Firestore → TTL → Créer une règle**) :

| Groupe de collections | Champ | Ce qui est supprimé |
|---|---|---|
| `onlineMatches` | `expiresAt` | Matchs du combat en ligne |
| `moves` | `expiresAt` | Coups des matchs (le TTL ne supprime pas les sous-collections) |
| `friendRequests` | `expiresAt` | Demandes d'ami, 30 jours après l'envoi (un refus bloque le renvoi jusque-là) |
| `gameInvites` | `expiresAt` | Invitations au combat en ligne, 30 minutes après l'envoi |

La suppression par TTL n'est pas immédiate (jusqu'à 24 h environ) : l'app ne s'y fie pas, elle juge elle-même qu'une invitation a expiré.

---

## Dépannage

| Symptôme | Cause probable |
|---|---|
| Profil : « Comptes indisponibles dans cette build » | `app/google-services.json` absent : refais l'étape 2 puis resynchronise Gradle |
| Pas de bouton « Continuer avec Google » | `google-services.json` trop ancien (sans client web) : retélécharge-le |
| La connexion Google échoue alors que le sélecteur s'est ouvert | Empreinte SHA-1 / SHA-256 de ta clé debug non enregistrée (étape 3) |
| Émulateur : aucun compte Google proposé | Utilise une image avec Google Play et ajoute un compte Google dans les paramètres de l'émulateur |
| `INSTALL_FAILED_TEST_ONLY` avec `adb install` | Ajoute `-t` : `adb install -r -t app/build/outputs/apk/debug/app-debug.apk` |
