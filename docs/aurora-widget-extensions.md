# Ajouter des widgets à Aurora

Un WAR additionnel peut fournir plusieurs widgets. Silverpeas fusionne son contenu
avec celui de l’application lors de l’installation. Déclarez le WAR dans le bloc
`dependencies` de `silverpeas.gradle`, puis réinstallez et redéployez Silverpeas.

```groovy
silverpeas "org.silverpeas.looks.widgets:silverpeas-widgets-more-war:${project.version}@war"
```

Le [WAR de démonstration](../examples/aurora-widgets-demo/README.md) fournit deux
widgets et peut être assemblé manuellement à partir de ses sources. Il est
hors du build et du déploiement standard du dépôt.

## Structure du WAR

```text
WEB-INF/
  aurora/
    widgets/
      acme-links.properties
      acme-notices.properties
    widget-views/
      acme-links/
        render.jsp
        editor.jsp
      acme-notices/
        render.jsp
```

Le nom du descripteur est l’identifiant stable du widget. Utilisez un préfixe
propre à votre organisation ou à votre module pour éviter les collisions lors de
l’assemblage. Conservez cet identifiant et les noms de champs lors des mises à jour
pour retrouver les widgets déjà configurés.

## Déclarer un widget

Exemple de fichier `acme-links.properties` encodé en UTF-8.

```properties
title=Useful links
title.fr=Liens utiles
description=Show your team's resources
description.fr=Affichez les ressources de votre équipe
category=services
kinds=skins spaces
zones=main right
render=render.jsp
fields=label
field.label=Link label
field.label.fr=Libellé du lien
```

| Propriété | Valeur |
| --- | --- |
| `title` | Libellé de repli du catalogue et titre initial du widget. Obligatoire. |
| `description` | Description facultative du catalogue. |
| `category` | `content` (par défaut), `community` ou `services`. |
| `kinds` | Pages compatibles, `skins` pour l’accueil général et `spaces` pour les accueils d’espace. Les deux sont autorisés par défaut. |
| `zones` | Identifiants de zones proposés par l’éditeur, séparés par des espaces. Toutes les zones de la disposition sont proposées par défaut. Les déplacements dans la gestion des dispositions restent possibles. |
| `render` | Nom obligatoire du JSP de rendu, sous `WEB-INF/aurora/widget-views/<identifiant>/`. |
| `fields` | Noms des paramètres, séparés par des espaces. Les valeurs sont des chaînes de 2 000 caractères au plus, enregistrées par instance de widget. |
| `field.<nom>` | Libellé du paramètre dans le formulaire Aurora. |
| `editor` | Nom facultatif d’un JSP placé à côté du rendu et inclus dans le formulaire Aurora. |

Ajoutez un suffixe de langue à `title`, `description` et aux libellés de champs
pour les traduire, par exemple `.fr` ou `.fr-ca`. Sans JSP d’édition, Aurora
affiche un champ texte par paramètre déclaré. Un JSP d’édition personnalisé doit
fournir des contrôles nommés `setting.<nom>`, à l’intérieur du formulaire
Aurora existant. Un champ absent de la soumission conserve sa valeur précédente.
Envoyez une chaîne vide pour effacer une valeur.

## Écrire les fragments JSP

Exemple de `render.jsp` pour `acme-links`. Aurora rend le titre et le conteneur
du widget. Le fragment rend son contenu.

```jsp
<%@ page pageEncoding="UTF-8" %>
<%@ taglib uri="jakarta.tags.core" prefix="c" %>
<p><c:out value="${requestScope.auroraWidgetSettings.label}" /></p>
```

Le rendu reçoit `auroraWidgetId` et `auroraWidgetSettings` dans la requête.
Les attributs `homepageKind`, `homepageOwner`, `homepageBaseOwner` et
`homepageLanguage` fournissent le contexte de la page. Les paramètres saisis
par les administrateurs doivent être échappés selon leur contexte de sortie.
Le JSP d’édition reçoit en plus `auroraWidgetFields`, la table des libellés
localisés par nom de champ.

Aurora lit les descripteurs au premier accès après déploiement. Un descripteur
invalide ou dont un JSP est absent est ignoré et signalé dans le journal.
Si le WAR est retiré, les widgets concernés cessent de s’afficher mais restent
dans les dispositions, où ils peuvent être supprimés. Réinstaller le module
avec les mêmes identifiants rétablit leur rendu.

## Affichage dans spmobile

Aurora utilise le JSP déclaré par `render` pour produire le fragment HTML
fourni à spmobile. Le même module et le même descripteur servent aux deux
interfaces. Les règles de visibilité de la page et du widget s’appliquent
aussi sur mobile.

Le fragment mobile accepte notamment le texte, les listes, les tableaux, les
liens et les images. Pour les liens et les images de l’instance, utilisez des
URL commençant par le chemin de contexte Silverpeas, par exemple via
`<c:url>`. Le filtrage HTML retire les scripts, formulaires, iframes et styles
du JSP. Une interaction qui repose sur ces éléments demande une prise en charge
spécifique.
