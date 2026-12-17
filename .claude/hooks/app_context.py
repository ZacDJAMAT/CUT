"""UserPromptSubmit : rappelle à chaque demande les skills et les garde-fous du projet CUT."""
import sys

sys.stdout.reconfigure(encoding="utf-8")
print(
    "Rappel du projet CUT (hook) : pour toute demande qui touche l'application, charge avec l'outil Skill, "
    "s'ils ne le sont pas déjà dans cette session : `ponytail` (niveau full) pour le code, `caveman` pour tes "
    "réponses (en français ; ce qui est écrit dans le dépôt reste en prose normale), et `unslop:unslop` dès que "
    "le travail touche le visuel d'un écran ou d'un composant (ses principes web se traduisent en Compose et dans "
    "le thème CUT, le thème reste la référence). Garde-fous : `.claude/rules/combat.md` (gel du combat levé, règles du jeu inchangées), "
    "`.claude/rules/orientation.md` (portrait uniquement)."
)
