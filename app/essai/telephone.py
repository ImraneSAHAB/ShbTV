"""Essaie l'APK signé sur un téléphone Android : touche les boutons, lit une chaîne et un film.

Usage : python3 app/essai/telephone.py ShbTV.apk, avec un seul appareil branché à adb.
"""
import re
import subprocess
import sys
import time
import xml.etree.ElementTree as ET

PAQUET = "fr.isahab.shbtv"


def adb(*args):
    return subprocess.run(["adb", *args], capture_output=True, text=True, timeout=120).stdout


def ecran():
    """L'arbre de ce qui est affiché. Un écran qui bouge trop ne se lit pas : on réessaie."""
    for _ in range(10):
        adb("shell", "rm", "-f", "/sdcard/ecran.xml")
        adb("shell", "uiautomator", "dump", "/sdcard/ecran.xml")
        try:
            return ET.fromstring(adb("exec-out", "cat", "/sdcard/ecran.xml"))
        except ET.ParseError:
            time.sleep(1)
    raise AssertionError("l'écran est illisible")


def elements():
    """Chaque texte à l'écran, avec sa place."""
    vus = {}
    for n in ecran().iter("node"):
        place = [int(v) for v in re.findall(r"\d+", n.get("bounds"))]
        for nom in (n.get("text"), n.get("content-desc")):
            if nom:
                vus.setdefault(nom, place)
    return vus


def verifier_sens(couche, reproche, secondes=15):
    """Attend que l'écran soit couché, ou droit."""
    fin = time.time() + secondes
    while (ecran().get("rotation") in ("1", "3")) != couche:
        assert time.time() < fin, f"{reproche}. À l'écran : {list(elements())}"


def attendre(motif, secondes=30):
    fin = time.time() + secondes
    while True:
        vus = elements()
        for nom, place in vus.items():
            if re.search(motif, nom):
                return nom, place
        if time.time() > fin:
            raise AssertionError(f"« {motif} » n'apparaît pas. À l'écran : {list(vus)}")


def taper(x, y):
    adb("shell", "input", "tap", str(x), str(y))
    time.sleep(1)


def toucher(motif, secondes=30):
    _, (x1, y1, x2, y2) = attendre(motif, secondes)
    taper((x1 + x2) // 2, (y1 + y2) // 2)


def couleurs():
    """Nombre de teintes à l'écran : quelques dizaines pour l'interface seule, des centaines avec les affiches."""
    image = subprocess.run(["adb", "exec-out", "screencap"], capture_output=True, timeout=60).stdout[16:]
    return len({(image[i] >> 4, image[i + 1] >> 4, image[i + 2] >> 4) for i in range(0, len(image) - 3, 4 * 7)})


def essayer_tele():
    """Même appli sur un écran de télé, avec les flèches de la télécommande."""
    adb("shell", "am", "force-stop", PAQUET)
    adb("shell", "wm", "size", "1920x1080")
    adb("shell", "wm", "density", "320")
    time.sleep(5)
    adb("shell", "am", "start", "-W", "-n", f"{PAQUET}/.MainActivity")
    attendre("chaînes et")

    def fleche(sens, fois):
        for _ in range(fois):
            adb("shell", "input", "keyevent", f"KEYCODE_DPAD_{sens}")
            time.sleep(0.7)
        time.sleep(1)
        return next((p[1] for n, p in elements().items() if "chaînes et" in n), -1)

    haut = fleche("UP", 3)
    bas = fleche("DOWN", 3)
    assert bas < haut, "la page d'accueil ne descend pas"
    assert fleche("UP", 3) == haut, "le titre de l'accueil reste coupé quand on remonte"


def reculer():
    adb("shell", "input", "keyevent", "KEYCODE_BACK")
    time.sleep(2)


def essayer(apk):
    print(adb("install", "-r", apk))
    adb("shell", "am", "start", "-W", "-n", f"{PAQUET}/.MainActivity")
    attendre("Ajoute ta playlist", 60)
    largeur, hauteur = [int(v) for v in re.findall(r"\d+", adb("shell", "wm", "size"))[-2:]]
    vus = elements()
    for onglet in ("Accueil", "Direct", "Films", "Playlist", "Réglages"):
        x1, y1, x2, y2 = vus[onglet]
        assert 0 <= x1 < x2 <= largeur and y2 <= hauteur, f"l'onglet {onglet} sort de l'écran"

    toucher("^Réglages$")
    attendre("Rechercher une mise à jour")
    toucher("^Playlist$")
    toucher("^Identifiants$")
    attendre("Mot de passe")
    toucher("Essayer avec la playlist de test")
    attendre("titres chargés", 60)

    toucher("^Direct$")
    toucher("Test Tears of Steel")
    attendre("À l'écran")
    fin = time.time() + 60
    while (vus := elements()) and "Connexion" in vus:
        assert time.time() < fin, "la chaîne reste en connexion"
    assert "Réessayer" not in vus, f"la chaîne ne se lit pas : {list(vus)}"
    verifier_sens(False, "une chaîne doit s'ouvrir droite, au-dessus de sa liste")
    # Les commandes s'effacent en 4 secondes, moins qu'il n'en faut pour lire l'écran. En pause, elles restent.
    milieu = vus["Test Tears of Steel"][1] - largeur // 3
    for _ in range(3):
        taper(largeur // 2, milieu)
        taper(largeur // 2, milieu)
        if "Lire" in elements():
            break
    toucher("^Plein écran$", 10)
    verifier_sens(True, "le plein écran ne tourne pas l'image")
    # Android explique une seule fois comment sortir du plein écran, et ce message prend le premier retour.
    for nom, (x1, y1, x2, y2) in elements().items():
        if nom in ("Got it", "OK"):
            taper((x1 + x2) // 2, (y1 + y2) // 2)
    reculer()
    verifier_sens(False, "retour ne quitte pas le plein écran")
    attendre("À l'écran")
    reculer()

    toucher("^Films$")
    attendre("Big Buck Bunny")
    fin = time.time() + 20
    while (teintes := couleurs()) < 200 and time.time() < fin:
        time.sleep(2)
    print(f"::{'notice::Affiches chargées' if teintes >= 200 else 'warning::Affiches absentes'} ({teintes} teintes)")
    toucher("Big Buck Bunny")
    toucher("^Regarder$")
    # ShbTV retient la position à partir de 20 secondes : c'est la preuve que le film avance.
    time.sleep(50)
    verifier_sens(True, "un film doit se regarder en largeur")
    reculer()
    reprise, _ = attendre("Reprendre à")
    verifier_sens(False, "l'écran reste couché après le film")
    essayer_tele()
    plantages = adb("logcat", "-d", "-b", "crash")
    assert PAQUET not in plantages, plantages[-1500:]
    return reprise


if __name__ == "__main__":
    try:
        reprise = essayer(sys.argv[1])
        print(f"::notice::Téléphone Android {adb('shell', 'getprop', 'ro.build.version.release').strip()} : onglets, playlist de test, chaîne, plein écran, film ({reprise}) et accueil à la télécommande vérifiés")
    except Exception as e:
        plantage = adb("logcat", "-d", "-b", "crash")[-1500:]
        print("::error::" + f"{type(e).__name__} : {e}\n{plantage}".replace("%", "%25").replace("\n", "%0A"))
        sys.exit(1)
