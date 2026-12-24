<div align="center">

<img src="assets/logo.png" alt="SkyHand" width="140">

# SHCodex

*Un codex de zones à découvrir avec WorldGuard.*

<img src="https://img.shields.io/badge/Paper-26.4-f2a900?style=for-the-badge" alt="Paper 26.4"> <img src="https://img.shields.io/badge/Java-25-e76f00?style=for-the-badge" alt="Java 25"> <img src="https://img.shields.io/badge/SkyHand-Opale-3aa655?style=for-the-badge" alt="SkyHand Opale">

</div>

---

## Présentation

Un codex de zones à découvrir avec WorldGuard.

Une téléportation qui arrive sur un autre joueur (`/tpa`, `/tpahere`) est refusée quand elle mène dans une zone du codex que le voyageur n'a pas encore découverte : pour montrer un lieu à un ami, il faut l'y emmener à pied. Les warps, le spawn, l'île et la téléportation du `/codex` ne sont pas concernés (section `teleportation` de config.yml, permission `shcodex.teleportation.libre`).

Utilisé sur : **Opale**.

## Dépendances

- Obligatoires : `WorldGuard`
- Optionnelles : `PlaceholderAPI`

## Commandes

| Commande | Alias | Description | Permission |
|---|---|---|---|
| `/codex` | `/shcodex`, `/regions` | Ouvre le menu du Codex, sauf dans un monde de `blacklist-worlds` ; une sous-commande inconnue fait de même. | `shcodex.use` |
| `/codex reload` | | Relit `config.yml`, `regions.yml` et `menu.yml` ; si l'un est illisible, rien ne change et la réponse dit lequel et pourquoi. | `shcodex.admin` |
| `/codex admin <joueur> <list\|unlock\|lock> [région]` | | Voir, débloquer ou reverrouiller les régions d'un joueur. | `shcodex.admin` |

## Placeholders

| Placeholder | Valeur |
|---|---|
| `%shcodex_discovered_count%` | régions de `regions.yml` que le joueur a découvertes (une région retirée, à la fin d'une fête, n'est plus comptée) |
| `%shcodex_total_count%` | régions de `regions.yml` |
| `%shcodex_is_discovered_<région>%` | `true` ou `false`, vide si la région n'est pas dans `regions.yml` |
| `%shcodex_name_<région>%` | son nom affiché |

## Données

Chaque découverte est écrite tout de suite dans `playerdata/<uuid>.yml`, par remplacement du fichier (un arrêt brutal pendant l'écriture laisse l'ancien intact, le joueur n'est pas récompensé une seconde fois). `stats.yml` (joueurs par région) est écrit quelques secondes après une découverte, en une fois pour toutes celles de l'intervalle, et à l'arrêt. Rendu illisible par une faute à la main, un de ces fichiers est gardé sous le nom `<fichier>.illisible`, jamais écrasé. Les récompenses sont jouées sur le fil principal du serveur ; un déplacement dans un monde qui n'a aucune zone dans `regions.yml` n'interroge pas WorldGuard.

## Un lieu découvert

- Icône : `item-discovered.material` de `regions.yml`, une par lieu (les lignes du jeu des objets sont masquées).
- Clic : `item-discovered.click-action` (`COMMAND:warp <nom>`), lancé comme si le joueur avait tapé la commande (les blocages de commandes, en combat ou en parcours, s'appliquent). La mention du clic vient de `click-hint` (`menu.yml`). `click-if` limite le clic à un moment (ex. `%shchristmaspresents_phase% == village`).
- Histoire : les lignes de `lore`, où `{secret}` devient `secret.done` si `secret.done-if` est rempli (quête secrète finie), sinon `secret.otherwise`. Un lieu pas découvert ne montre que son objet « ??????? », sans clic.

## Lignes communes du menu

`region-extra-lore` (menu.yml) ajoute des lignes sous la description de toutes les régions, découvertes ou non. `{region_id}` y est l'identifiant de la région, et les placeholders PlaceholderAPI sont lus ; une ligne dont les placeholders ne donnent rien disparaît :

```yaml
region-extra-lore:
  undiscovered:
    - "%shcollectibles_zone_{region_id}%"
  discovered:
    - "%shcollectibles_zone_{region_id}%"
```

## Permissions

| Permission | Description | Par défaut |
|---|---|---|
| `shcodex.use` | Permet d'utiliser la commande /codex pour ouvrir le menu. | `true` |
| `shcodex.admin` | Permet d'utiliser les commandes d'administration du Codex (ex: /codex reload). | `op` |
| `shcodex.discover.*` | Permet de découvrir toutes les régions du Codex. | `true` |
| `shcodex.teleportation.libre` | Téléportation sur un joueur jamais refusée, même vers une zone pas encore découverte. | `op` |

## Configuration

Fichiers par défaut, avec des valeurs d'exemple. Cliquez sur un fichier pour l'ouvrir :

<pre>
plugins/SHCodex/
├── <a href="src/main/resources/config.yml">config.yml</a>
├── <a href="src/main/resources/menu.yml">menu.yml</a>
├── <a href="src/main/resources/regions.yml">regions.yml</a>
├── playerdata/ <i>(un fichier par joueur)</i>
└── stats.yml
</pre>

## Compilation

Java 25 et Maven :

```bash
mvn clean package
```

Le pom parent et les classes communes viennent de [SHSocle](https://github.com/CryLegende/SHSocle) : `mvn install` dans son dossier avant la première compilation.

Le jar est généré dans `target/`.

---

<div align="center">

<sub>Développé par <b>Cry_Legende</b> pour le serveur <b>SkyHand</b> · Tous droits réservés</sub>

</div>
