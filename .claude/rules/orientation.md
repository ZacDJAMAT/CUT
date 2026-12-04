# Règle : portrait uniquement

Décision de l'utilisateur du 2026-12-04 : l'application ne gère pas le mode paysage. L'orientation sera verrouillée en portrait plus tard, par l'utilisateur. Règle pour tous les agents (game-*, gambling-*). En cas de conflit avec une demande ou un plan, signale-le avant d'agir.

## Interdit

- Écrire du code, une mise en page ou une ressource propre au paysage : test d'orientation (`Configuration.ORIENTATION_*`, `isLandscape`), dossiers `res/*-land`, variante de mise en page ou de marges « pour le paysage ».
- Proposer du travail paysage dans un plan, ou relever un constat de revue (visuelle, architecture, sécurité) sur le rendu en paysage.
- Verrouiller l'orientation (`screenOrientation`, `requestedOrientation`) sans demande explicite de l'utilisateur : c'est son étape à lui.

## Autorisé

- Gérer une hauteur réduite qui n'est pas due au paysage : grande police (200 %), clavier ouvert, petit écran (360 × 640 dp), mode multi-fenêtre.
- Garder l'existant : les adaptations paysage déjà présentes ne se suppriment pas au passage. Leur retrait se fait seulement à la demande de l'utilisateur.

## Contrôle automatique

`.claude/hooks/guard.py` refuse une écriture qui ajoute un test d'orientation ou crée un fichier sous `res/*-land`.
