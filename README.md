<p align="center"><img src="pc/icone.png" width="112" alt=""></p>
<h1 align="center">ShbTV</h1>
<p align="center">Ta playlist IPTV sur ta télé et ton téléphone Android, ton PC Windows ou ton PC Linux.</p>

<img src="docs/direct.webp" alt="La page Direct : les chaînes avec leur logo à gauche, la chaîne en cours à droite">

ShbTV ne fournit aucune chaîne ni aucun film : tu ajoutes ta propre playlist M3U.

## Télécharger

| Appareil | Fichier | Pour l'ouvrir |
| --- | --- | --- |
| Windows 10 et 11 | [ShbTV-PC.exe](https://github.com/ImraneSAHAB/ShbTV/releases/latest/download/ShbTV-PC.exe) | Double-clique dessus, il n'y a rien à installer |
| Linux, toutes distributions | [ShbTV.AppImage](https://github.com/ImraneSAHAB/ShbTV/releases/latest/download/ShbTV.AppImage) | Autorise l'exécution dans les propriétés du fichier, puis double-clique dessus |
| Ubuntu, Debian, Mint | [ShbTV.deb](https://github.com/ImraneSAHAB/ShbTV/releases/latest/download/ShbTV.deb) | `sudo apt install ./ShbTV.deb` |
| Téléphone et tablette Android, Android TV, Google TV, Fire TV | [ShbTV.apk](https://github.com/ImraneSAHAB/ShbTV/releases/latest/download/ShbTV.apk) | Sur un téléphone, ouvre le lien et autorise l'installation. Sur une télé, copie-le avec une clé USB ou une appli comme Downloader |

- **Windows** peut afficher un avertissement, car l'exe n'est pas signé : « Informations complémentaires », puis « Exécuter quand même ».
- **Windows** : le premier lancement de chaque version prend quelques secondes, les suivants sont directs. ShbTV se range dans `%LOCALAPPDATA%\ShbTV` ; pour le retirer du PC, efface ce dossier et l'exe.
- **Linux et Windows** : il faut un PC 64 bits Intel ou AMD.
- **Télé et téléphone** : il faut Android 7 ou plus récent. Les télés Samsung et LG et les Fire TV sous Vega OS ne lisent pas les APK.

Toutes les versions sont sur [la page Releases](https://github.com/ImraneSAHAB/ShbTV/releases).

## Ajouter ta clé

Clique sur « + Playlist », puis colle l'adresse de ta playlist ou dépose ton fichier `.m3u`. Sur la télé, l'onglet Playlist affiche une adresse à ouvrir sur ton téléphone, pour ne rien taper à la télécommande.

Si on t'a donné un serveur, un identifiant et un mot de passe, l'adresse s'écrit comme ça :

```
http://SERVEUR:PORT/get.php?username=IDENTIFIANT&password=MOTDEPASSE&type=m3u_plus&output=ts
```

Ta playlist reste sur ton appareil. Ne partage pas cette adresse, elle contient ton mot de passe.

Pas d'abonnement ? L'appli PC s'ouvre avec une playlist de test : quelques chaînes gratuites et des films libres de droits. Sur la télé, charge cette adresse :

```
https://raw.githubusercontent.com/ImraneSAHAB/ShbTV/features-ima/exemples/test.m3u
```

## Ce que tu peux faire

| | PC | Télé et téléphone |
| --- | :-: | :-: |
| Direct, par catégorie et avec le logo des chaînes | Oui | Oui |
| Films avec affiches, fiche et reprise de lecture | Oui | Oui |
| Favoris | Oui | Oui |
| Six thèmes : Automatique, Ciel, Lavande, Sable, Nuit, Noir | Oui | Oui |
| Mise à jour depuis l'appli | Oui | Oui |
| Séries, guide TV, dossiers et recherche | Oui | Pas encore |
| Aperçu d'une chaîne au passage de la souris | Oui | Non |

Les catégories, les logos et les affiches sont ceux de ta playlist (`group-title` et `tvg-logo`).

### Le mode télé, sur PC

<img src="docs/tele.webp" alt="Le mode télé : l'image en plein écran et la liste des chaînes par-dessus, à gauche">

Appuie sur F : l'image prend tout l'écran. Une flèche à gauche ou à droite ouvre la liste des chaînes par-dessus l'image, sans la couper.

| Touche | Effet |
| --- | --- |
| Haut, bas | Changer de chaîne |
| Gauche, droite | Ouvrir les chaînes en mode télé, ou avancer dans un film |
| 0 à 9 | Aller à un numéro de chaîne |
| F | Mode télé |
| Espace | Pause |
| M | Couper le son |
| G | Guide TV |
| / | Rechercher |
| Échap | Fermer |

### Sur la télé

<img src="docs/android.webp" alt="L'accueil de ShbTV sur une télé Android">

Sur une télé, l'appli Android se pilote à la télécommande et tient dans 1 Go de RAM : l'APK pèse moins de 3 Mo. Sur un téléphone, les onglets passent en bas et tout se fait au doigt.

### Si une chaîne se coupe

Beaucoup d'abonnements n'acceptent qu'une connexion à la fois. ShbTV ne prend jamais d'aperçu sur le serveur en train de jouer, mais tu peux aussi couper les aperçus dans Réglages.

## Développer

| Dossier | Contenu |
| --- | --- |
| `pc` | Appli Windows et Linux, en HTML et JavaScript avec Electron |
| `app` | Appli Android pour la télé et le téléphone, en Kotlin avec Compose et Media3 |
| `core` | Lecture des playlists M3U et comparaison des versions, sans Android |
| `exemples` | Playlist de test |

Pour le PC, avec Node 24 :

```sh
cd pc
npm ci
npm start
npm test
npm run exe     # sous Windows
npm run linux   # sous Linux
```

Pour Android, avec le JDK 21 et le SDK Android 37.1 :

```sh
./gradlew :app:assembleDebug
./gradlew :core:test :app:testDebugUnitTest
```

Les tests d'écran parcourent l'appli avec les touches de la télécommande, puis au doigt sur un téléphone, et rangent leurs captures dans `app/build/captures`.

### Sortir une version

1. Mets le même numéro dans `pc/package.json`, `pc/package-lock.json` et `app/build.gradle.kts`.
2. Crée une version avec le tag `vX.Y.Z` depuis la page Releases, ou pousse ce tag.
3. GitHub Actions teste les applis, puis ajoute l'exe, l'AppImage, le `.deb` et l'APK à la version.

Les applis déjà installées la trouvent ensuite dans Réglages, avec « Rechercher une mise à jour ».

L'APK doit toujours être signé avec la même clé. Dépose-le déjà signé dans `app/signe`, sous le nom `ShbTV-X.Y.Z.apk`, ou laisse GitHub Actions le signer avec deux secrets dans Settings > Secrets and variables > Actions : `SHBTV_CLE_BASE64`, le fichier de clé encodé en base64, et `SHBTV_CLE_MDP`, son mot de passe.

Garde une copie de la clé : sans elle, les télés déjà équipées refuseront les mises à jour.

## Licences

Les polices Gabarito et Figtree sont sous licence SIL Open Font 1.1, voir `licences`.

Les captures montrent Big Buck Bunny et Tears of Steel, © Blender Foundation, sous licence CC BY 3.0. Les logos appartiennent à leurs chaînes.
