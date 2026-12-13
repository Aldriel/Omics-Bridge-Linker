# Omics-Bridge Linker

Outil en Java 21 qui relie un résultat de transcriptomique et un résultat de métabolomique
sur les voies et les réactions humaines de Reactome (version 97) :

- lire une table de gènes et une table de métabolites (tabulation, virgule ou point-virgule),
  y compris les sorties de DESeq2, edgeR, limma et MetaboAnalyst ;
- reconnaître les identifiants : symbole HGNC, alias, Ensembl ou UniProt pour les gènes ;
  ChEBI, HMDB, KEGG ou nom courant pour les métabolites ;
- tester l'enrichissement conjoint de chaque voie (hypergéométrique, correction de
  Benjamini-Hochberg), sur Reactome entier ou seulement sur les éléments mesurés ;
- retenir les carrefours : une réaction où une enzyme différentielle rencontre un métabolite
  différentiel, avec la concordance des sens ;
- dessiner le réseau en trois colonnes (métabolites, réactions, gènes) ;
- produire un rapport PDF et les tableaux, en français ou en anglais.

Le même modèle est servi par deux applications indépendantes, toutes deux en architecture MVC :
une application **desktop JavaFX** et une application **web React**, prévue pour
[omicsbridge.maximeethier.com](https://omicsbridge.maximeethier.com).

## Données d'exemple

L'exemple « tumeur hypoxique » est **inventé par Omics-Bridge Linker** (effet Warburg). La
glycolyse et l'export du lactate montent, le cycle de Krebs baisse ; le lactate, le succinate
et le 2-hydroxyglutarate s'accumulent. Les identifiants mélangent volontairement Ensembl,
UniProt, alias, HMDB, KEGG, ChEBI et des noms, avec quelques lignes inconnues. Ce ne sont pas
des données de patients.

## Bibliothèque embarquée

Les tables sous `core/src/main/resources/com/bioinfo/omicsbridge/reactome/` sont construites
par `tools/reactome/build-data.mjs` à partir de :

- [Reactome](https://reactome.org) 97, Homo sapiens (CC BY 4.0) ;
- les fichiers plats [ChEBI](https://www.ebi.ac.uk/chebi) (CC BY 4.0) : noms, correspondances
  HMDB et KEGG, acides et bases conjugués, tautomères ;
- le jeu complet [HGNC](https://www.genenames.org) (CC0) : symboles, alias, Ensembl, UniProt.

Seules les entrées humaines sont gardées. Ces données restent sous leurs licences d'origine ;
la licence Apache 2.0 du dépôt couvre le code. Les sources sont rappelées dans `SOURCES.txt`,
à côté des tables.

Le dossier de téléchargement doit contenir `hgnc.txt`, `ReactomePathways.txt`,
`ReactomePathwaysRelation.txt`, `UniProt2Reactome.txt`, `ChEBI2Reactome.txt`,
`UniProt2Reactome_PE_Reactions.txt`, `ChEBI2Reactome_PE_Reactions.txt`,
`chebi_compounds.tsv.gz`, `chebi_relation.tsv.gz`, `chebi_database_accession.tsv.gz` et
`chebi_names.tsv.gz`.

```bash
node tools/reactome/build-data.mjs <dossier de téléchargement>
```

## Réglages

| Réglage | Valeur de départ | Rôle |
|---|---|---|
| p ajustée max | 0,05 | Un élément est différentiel si sa p ajustée est au plus cette valeur, dans (0, 1] |
| \|log2FC\| min | 1 | et si la valeur absolue de son log2 fold change atteint au moins ce seuil, dans [0, 20] |
| Plafond des carrefours | 150 | Les métabolites présents dans plus de réactions (ATP, eau, NAD+, CO2) sont ignorés |
| Fond | Reactome | Ou seulement les éléments mesurés, si la case est cochée |

## Organisation du dépôt

```
core/       Modèle partagé (Maven, omicsbridge-core) : tables, Reactome, résolution,
            enrichissement, carrefours, réseau, exemple, rapport PDF et façade OmicsBridgeService
desktop/    Application desktop (Maven, omicsbridge-desktop) : vue JavaFX, contrôleur, aide, i18n
server/     API REST (Maven, omicsbridge-server) : espaces de travail en mémoire, port 7075
web/        Application web (npm) : React + TypeScript + Vite, port 5178
deploy/     Installation sur un serveur Ubuntu (systemd + Caddy)
config/     Règles Checkstyle communes aux modules Java
tools/      Reconstruction des tables Reactome
```

### Architecture MVC et patrons de conception

| Couche | Desktop | Web |
|---|---|---|
| Modèle | `core` (`OmicsBridgeService`) + `DesktopModel` | `core` via l'API REST ; `web/src/model` |
| Vue | `MainView` (JavaFX, sans calcul) | `web/src/views` |
| Contrôleur | `MainController` | `ApiHandler` et les actions de `App` |

- **Façade** : `OmicsBridgeService` est le seul point d'entrée vers le modèle.
- **Chaîne de responsabilité** : chaque identifiant traverse des règles (symbole, alias,
  accession, nom) jusqu'à la première qui le reconnaît.
- **Objets immuables** : les mesures, les réglages et le résultat sont des `record`.

## Application desktop

- Ouverture d'une table de gènes, d'une table de métabolites, ou de l'exemple simulé.
- Interface **bilingue** et **taille du texte** réglable (Ctrl + / Ctrl − / Ctrl 0), mémorisées.
- Menu **Aide** : guide d'utilisateur.

```powershell
.\mvnw -pl desktop javafx:run
```

L'archive Windows autonome se construit avec `desktop/package-windows.ps1` (JDK 21, `jlink` et
`jpackage`). Elle produit `desktop/target/dist/Omics-Bridge-Linker-0.1.0-windows-x64.zip`.
L'exécutable s'appelle `OmicsBridge.exe`.

## Application web

Les mêmes calculs et les mêmes textes. Les fichiers restent **en mémoire** 30 minutes, jamais sur
disque (20 Mo et 100 000 lignes au plus).

```powershell
.\mvnw -pl server exec:java              # API sur http://127.0.0.1:7075/api
cd web; npm ci; npm run dev              # http://localhost:5178
```

## Qualité du code

- Aucune ligne ne dépasse 100 colonnes. Java formaté en indentation de 4 espaces, TypeScript avec
  Prettier.
- Checkstyle, ESLint et l'intégration continue GitHub (`.github/workflows/ci.yml`).
- JaCoCo et Vitest exigent **95 % des lignes** et **90 % des branches**.
- **134 tests automatisés** : 96 tests JUnit (résolution des identifiants, hypergéométrique,
  Benjamini-Hochberg, enrichissement, carrefours, lecture des tables, qualité du Reactome
  embarqué, contrat de l'API REST, bureau JavaFX), 24 tests Vitest et 14 parcours Playwright
  (7 scénarios en français et en anglais, dont la lactate déshydrogénase reconnue comme
  premier carrefour de l'exemple).
- Une vérification quotidienne (`.github/workflows/monitor.yml`) contrôle le site en ligne de
  l'extérieur : son serveur répond, et le verrou Metabolix n'ouvre l'application qu'à un compte.

```powershell
.\mvnw verify
cd web; npm run check
npm run test:e2e:local
```

## Déploiement

Le site est prévu sur le serveur Ubuntu déjà utilisé par les autres applications, avec un tas Java
de **384 Mo**. Après `npm run build` :

```bash
bash setup-server.sh omicsbridge.maximeethier.com
```

Il faut un enregistrement DNS `omicsbridge.maximeethier.com` vers le même droplet. Un droplet plus
gros n'est nécessaire que si `free -h` montre moins d'environ 500 Mo disponibles une fois les
autres applications démarrées. Tant que le DNS et ce script n'ont pas été appliqués, la
vérification quotidienne ne peut pas aboutir.

## Licence

Copyright 2026 Maxime Ethier - Consultant en Bioinformatique/Biocomputing Consultant.

Ce projet est distribué sous la licence Apache 2.0 : voir le fichier [`LICENSE`](LICENSE).
