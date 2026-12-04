"""PreToolUse : bloque les écritures dans le périmètre gelé et l'ajout de code paysage.

Règles : .claude/rules/combat.md, .claude/rules/orientation.md. Exit 2 = refus, le message va à Claude.
"""
import json
import os
import re
import sys

sys.stderr.reconfigure(encoding="utf-8")

FROZEN = [
    (r"app/src/main/java/com/saturne/cut/domain/battle/", "combat gelé (.claude/rules/combat.md)"),
    (r"app/src/main/java/com/saturne/cut/ui/screens/battle/", "combat gelé (.claude/rules/combat.md)"),
    (r"app/src/main/java/com/saturne/cut/ui/components/battle/", "combat gelé (.claude/rules/combat.md)"),
    (r"app/src/main/java/com/saturne/cut/data/local/CardEntityBattle\.kt", "combat gelé (.claude/rules/combat.md)"),
    (r"app/src/test/java/com/saturne/cut/(.*/)?battle/", "tests de combat gelés (.claude/rules/combat.md)"),
    (r"(^|/)local\.properties$", "secrets locaux (clé TMDB)"),
    (r"(^|/)google-services\.json$", "configuration Firebase, jamais modifiée par un agent"),
    (r"app/schemas/", "schéma Room généré par KSP : passe par ./gradlew :app:kspDebugKotlin"),
]
LAND_DIR = r"app/src/main/res/[a-z]+(-[a-zA-Z0-9]+)*-land(-|/)"
LAND_CODE = re.compile(
    r"ORIENTATION_LANDSCAPE|Configuration\.ORIENTATION_|\.orientation\s*[=!]=|\bisLandscape\b|\blandscape\s*[=:(]",
)
ORIENTATION_MSG = (
    "portrait uniquement (.claude/rules/orientation.md) : pas de code ni de ressource dédiés au paysage. "
    "Si la demande l'exige vraiment, signale le conflit à l'utilisateur au lieu de contourner."
)

# Commande shell qui écrit, déplace ou supprime (heuristique : se combine avec un chemin gelé cité).
SHELL_WRITE = re.compile(
    r"\bsed\s+(-\w+\s+)*-\w*i|\bperl\s+-\w*i|\b(rm|mv|cp|tee|truncate|touch|patch)\b|"
    r"\bgit\s+(checkout|restore|rm|mv|apply)\b|"
    r"(Set|Add|Clear)-Content|Out-File|(Remove|Move|Copy|New|Rename)-Item|"
    r"(?<![0-9&=-])>{1,2}(?!\s*(/dev/null|\$null|&))"
)


def norm(path: str) -> str:
    p = path.replace("\\", "/")
    root = os.environ.get("CLAUDE_PROJECT_DIR", "").replace("\\", "/").rstrip("/")
    if root and p.lower().startswith(root.lower() + "/"):
        p = p[len(root) + 1:]
    return p


def frozen_reason(path: str):
    p = norm(path)
    for pattern, reason in FROZEN:
        if re.search(pattern, p):
            return reason
    return None


def deny(msg: str):
    print(f"Bloqué par .claude/hooks/guard.py : {msg}", file=sys.stderr)
    sys.exit(2)


def landscape_added(old: str, new: str) -> bool:
    return len(LAND_CODE.findall(new)) > len(LAND_CODE.findall(old))


def main():
    data = json.load(sys.stdin)
    tool = data.get("tool_name", "")
    inp = data.get("tool_input", {}) or {}

    if tool in ("Bash", "PowerShell"):
        cmd = inp.get("command", "").replace("\\", "/")
        if SHELL_WRITE.search(cmd):
            for pattern, reason in FROZEN:
                if re.search(pattern.replace("(^|/)", "").rstrip("$"), cmd):
                    deny(f"cette commande semble écrire dans un chemin protégé : {reason}. "
                         "Si elle ne fait que lire, refais-la sans redirection ni commande d'écriture.")
            if re.search(LAND_DIR, cmd):
                deny(ORIENTATION_MSG)
        return

    path = inp.get("file_path") or inp.get("notebook_path") or ""
    if not path:
        return
    reason = frozen_reason(path)
    if reason:
        deny(f"{norm(path)} est protégé : {reason}.")
    p = norm(path)
    if re.search(LAND_DIR, p):
        deny(ORIENTATION_MSG)
    if not p.endswith((".kt", ".kts", ".xml")):
        return

    if tool == "Write":
        old = ""
        if os.path.exists(path):
            with open(path, encoding="utf-8", errors="ignore") as f:
                old = f.read()
        if landscape_added(old, inp.get("content", "")):
            deny(ORIENTATION_MSG)
    elif tool == "Edit":
        if landscape_added(inp.get("old_string", ""), inp.get("new_string", "")):
            deny(ORIENTATION_MSG)
    elif tool == "MultiEdit":
        for e in inp.get("edits", []):
            if landscape_added(e.get("old_string", ""), e.get("new_string", "")):
                deny(ORIENTATION_MSG)


if __name__ == "__main__":
    main()
