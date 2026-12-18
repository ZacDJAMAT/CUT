"""Stop : compile le Kotlin si des fichiers .kt/.kts ont changé depuis la dernière compilation réussie.

Échec -> exit 2 : Claude reçoit l'erreur et corrige avant de rendre la main (une seule relance, cf. stop_hook_active).
"""
import hashlib
import json
import os
import subprocess
import sys

sys.stderr.reconfigure(encoding="utf-8")

root = os.environ.get("CLAUDE_PROJECT_DIR") or os.getcwd()
stamp = os.path.join(root, "build", ".claude-compile-ok")


def git(*args):
    return subprocess.run(["git", *args], cwd=root, capture_output=True, text=True).stdout


def main():
    data = json.load(sys.stdin)
    changed = [
        f for f in (git("diff", "--name-only", "HEAD") + git("ls-files", "--others", "--exclude-standard")).split()
        if f.endswith((".kt", ".kts"))
    ]
    if not changed:
        return
    h = hashlib.sha256(git("diff", "HEAD", "--", *changed).encode())
    for f in changed:
        try:
            with open(os.path.join(root, f), "rb") as fh:
                h.update(fh.read())
        except OSError:
            pass
    digest = h.hexdigest()
    if os.path.exists(stamp) and open(stamp).read().strip() == digest:
        return

    gradlew = os.path.join(root, "gradlew.bat" if os.name == "nt" else "gradlew")
    env = dict(os.environ)
    # Sans JAVA_HOME, repli sur le JDK fourni avec Android Studio (Windows)
    jbr = r"C:\Program Files\Android\Android Studio\jbr"
    if not env.get("JAVA_HOME") and os.path.isdir(jbr):
        env["JAVA_HOME"] = jbr
    r = subprocess.run([gradlew, ":app:compileDebugUnitTestKotlin", "--quiet", "--console=plain"],
                       cwd=root, capture_output=True, text=True, env=env)
    if r.returncode == 0:
        os.makedirs(os.path.dirname(stamp), exist_ok=True)
        with open(stamp, "w") as fh:
            fh.write(digest)
        return
    if data.get("stop_hook_active"):
        return  # déjà relancé une fois : ne pas boucler (ex. échec présent avant le travail)
    tail = "\n".join((r.stdout + r.stderr).strip().splitlines()[-40:])
    print(f"La compilation Kotlin échoue (hook compile_on_stop) :\n{tail}", file=sys.stderr)
    sys.exit(2)


if __name__ == "__main__":
    main()
