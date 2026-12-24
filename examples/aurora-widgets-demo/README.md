# Widgets additionnels de démonstration pour Aurora

Cet exemple contient deux widgets, **Démo annonce** et **Démo bonjour**.
Aurora génère leur formulaire à partir du champ `message`. Les fragments JSP
affichent ce message en l’échappant avec `c:out`.

Ce dossier est indépendant du build Maven du dépôt et du WAR d’Aurora.
Pour essayer l’exemple, assemblez le WAR manuellement depuis ce dossier.

```bash
jar --create --file /tmp/aurora-widgets-demo.war -C . WEB-INF
mvn install:install-file \
  -Dfile=/tmp/aurora-widgets-demo.war \
  -DgroupId=org.silverpeas.looks.widgets \
  -DartifactId=aurora-widgets-demo-war \
  -Dversion=6.5-SNAPSHOT \
  -Dpackaging=war
```

Utilisez la version déclarée dans le `silverpeas.gradle` de votre instance à la
place de `6.5-SNAPSHOT` si nécessaire. Pour installer la démo, ajoutez ensuite
cette ligne au bloc `dependencies` de ce fichier et rechargez Silverpeas.

```groovy
silverpeas "org.silverpeas.looks.widgets:aurora-widgets-demo-war:${project.version}@war"
```

Les deux widgets apparaissent alors dans la catégorie **Contenu** du catalogue
Aurora pour les pages d’accueil générales et les pages d’accueil d’espace.

Voir le [guide des extensions Aurora](../../docs/aurora-widget-extensions.md)
pour les options de déclaration et les fragments JSP d’édition personnalisés.
