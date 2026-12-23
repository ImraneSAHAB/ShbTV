# ShbTV

Lecteur IPTV pour Android TV, Google TV et Fire TV sous Android. Pensé pour la télécommande et pour les petites télés à 1 Go de RAM.

ShbTV ne fournit aucune chaîne ni aucun film : tu ajoutes ta propre playlist M3U.

## Ce que fait l'appli

- Accueil avec la dernière chaîne, les films à reprendre et les favoris
- Direct par catégorie, avec le zapping aux touches haut et bas
- Films par catégorie, fiche et reprise de lecture
- Ajout de la playlist depuis un téléphone sur le même Wi-Fi, ou à la télécommande
- Six thèmes : Automatique, Ciel, Lavande, Sable, Nuit, Noir
- Mise à jour depuis les versions de ce dépôt, dans Réglages

Les épisodes de séries sont reconnus à l'import mais n'ont pas encore leur écran.

## Installer

1. Télécharge `ShbTV.apk` depuis [la dernière version](https://github.com/ImraneSAHAB/ShbTV/releases/latest).
2. Autorise les applis de sources inconnues sur la télé.
3. Ouvre l'APK, avec une clé USB ou une appli comme Downloader.

Il faut Android 7 ou plus récent. Les Fire TV sous Vega OS, les Samsung et les LG ne lisent pas les APK.

## Essayer sans abonnement

`exemples/test.m3u` contient quelques chaînes gratuites, des flux de test et des films libres de droits. Dans ShbTV, onglet Playlist, charge cette adresse :

```
https://raw.githubusercontent.com/ImraneSAHAB/ShbTV/features-ima/exemples/test.m3u
```

## Développer

Il faut le JDK 21 et le SDK Android 37.1.

```sh
./gradlew :app:assembleDebug
./gradlew :core:test :app:testDebugUnitTest
```

Les tests d'écran parcourent l'appli avec les touches de la télécommande et rangent leurs captures dans `app/build/captures`.

| Dossier | Contenu |
| --- | --- |
| `core` | Lecture des playlists M3U et comparaison des versions, sans Android |
| `app/.../donnees` | Base SQLite, préférences, import, page pour le téléphone, mises à jour |
| `app/.../ui` | Écrans et thèmes, en Compose |

## Sortir une version

Pousse un tag `vX.Y.Z`. GitHub Actions teste, signe l'APK et crée la version. L'appli la trouve ensuite avec « Rechercher une mise à jour ».

Deux secrets sont nécessaires dans Settings > Secrets and variables > Actions :

- `SHBTV_CLE_BASE64` : le fichier de clé, encodé en base64
- `SHBTV_CLE_MDP` : son mot de passe

Garde une copie de la clé. Sans elle, les télés déjà équipées refuseront les mises à jour.

## Polices

Gabarito et Figtree, sous licence SIL Open Font 1.1, voir `licences`.
