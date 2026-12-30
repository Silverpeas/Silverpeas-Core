# Recherche dans les PDF numérisés

L’indexeur de Core traite les pièces jointes de type application/pdf en arrière-plan.
Apache Tika extrait le texte natif en premier. Les pages vides, sans caractères
alphanumériques ou limitées à une pagination telle que « Page 2 sur 4 » sont candidates
à l’OCR. Une référence alphanumérique courte compte comme du texte natif.
Par défaut, une page avec un en-tête textuel plus long peut donc échapper à la reconnaissance.

### Images sur les pages contenant du texte

Pour les captures d’écran et les documents illustrés, activer à la fois
`pdf.ocr.enabled` et `pdf.ocr.embeddedImages.enabled`. Les pages sans texte
exploitable restent prioritaires. Le solde du plafond de pages est partagé entre
les pages illustrées, à raison d’une unité par page soumise à Tesseract, même
si elle comporte plusieurs images. Le délai et la limite de concurrence restent
communs à tout le PDF.

Core utilise le rendu final de la page pour lire les zones illustrées (216 ppp,
4 500 pixels au maximum par côté). Les pixels recadrés ou recouverts par un aplat
opaque ne sont donc pas lus dans les flux d’images bruts. Les masques et les
images de moins de 48 pixels sur un côté ou de moins de 20 000 pixels au total
sont écartés. Ces seuils sont appliqués à la source et au rendu. Les zones qui
se chevauchent peuvent être réunies. Une zone rendue à l’identique dans un même
PDF est reconnue une seule fois. La transcription complète est reproduite sur
chaque page concernée, y compris les répétitions, la ponctuation et les sauts de
ligne internes. L’ordre des zones dépend du rendu et ne garantit pas la restitution
des colonnes. Cette option augmente le coût de rendu.

Le rendu PDFBox des scans (300 ppp, au plus 4 500 pixels par côté) et Tesseract restent sur
le serveur. Le texte complète le champ de recherche existant. Le PDF, ses versions,
les métadonnées métier et les règles de visibilité restent inchangés.

## Réutilisation du texte reconnu

Pour les PDF indexés avec OCR activé, Core conserve le texte natif suivi du
complément OCR dans un fichier UTF-8. Le répertoire `derived-text` est situé
à côté du répertoire défini par `FileRepositoryManager.getUploadPath()`.
Il reprend le chemin relatif du PDF, y compris version et langue.
Exemple de fichier produit sur une installation standard

`data/derived-text/kmelia1/simpledoc_4/0_0/fr/document.pdf/content.txt`

Le fichier voisin `sha256` contient les empreintes du PDF, des paramètres
(langues, chemins, images intégrées, plafond de pages et révision) et du texte.
Lors d’une réindexation, même après redémarrage, Core vérifie ces empreintes
puis lit directement le texte valide sans analyse Tika ni appel à Tesseract.
Le PDF reste nécessaire pour contrôler son empreinte. Les recherches lisent Lucene.
Après remplacement de modèles au même emplacement, changer la révision.

Les fichiers hors du répertoire de dépôt, les échecs et les traitements partiels
ne sont pas persistés. En cas de texte absent, illisible ou altéré, Core relance
l’extraction. Le remplacement et la suppression de pièces jointes invalident les
textes associés. Lors du déplacement d’un document ou d’une version, les textes
dérivés suivent le répertoire source. Si leur déplacement échoue, le PDF reste
disponible et le texte manquant sera recalculé à la prochaine extraction.
Prévoir de l’espace disque pour l’ensemble des textes et réserver
l’accès au compte de service. Ne pas exposer ce répertoire via HTTP. Tout futur
consommateur doit vérifier les droits sur la pièce jointe et la validité du texte.
Le format `pages-v2` conserve les pages dans leur ordre d’origine. Chaque
en-tête `--- PAGE 1 ---` (numérotation à partir de 1) précède deux sections
`[Texte natif]` et `[Texte OCR]`. Une section sans texte reste vide.
Si le document contient une ligne identique à un libellé de structure ou
commençant par une barre oblique inverse, le fichier commence par
`--- ESCAPED ---`. Dans ce cas, chaque ligne de contenu concernée est préfixée
par une barre oblique inverse. Le service retire ce préfixe à la lecture.
Les anciens fichiers dont les libellés sont ambigus sont régénérés à la
prochaine extraction. Les autres restent utilisables.
Les libellés de présentation sont retirés avant indexation. La version du
format entre dans l’empreinte des paramètres. Les anciens textes sans pages
sont donc régénérés une fois à la prochaine indexation.

## Activer la reconnaissance

Installer Tesseract et les modèles sur chaque serveur qui indexe les fichiers.
Sous Ubuntu, les paquets sont tesseract-ocr, tesseract-ocr-fra et éventuellement
tesseract-ocr-eng. Avec le compte du service, vérifier les commandes suivantes.

```sh
tesseract --version
tesseract --list-langs
```

Si le chemin des modèles est personnalisé, utiliser aussi
`tesseract --tessdata-dir /chemin/tessdata --list-langs`.
Prévoir un répertoire temporaire accessible en écriture et suffisamment d’espace
pour les images de travail.

Configurer les valeurs dans
`properties/org/silverpeas/document/text/DocumentText.properties` via la procédure
habituelle de personnalisation de l’instance puis redémarrer Silverpeas.

Si une version précédente de la branche utilisait `IndexEngine.properties`,
transférer les personnalisations `pdf.ocr.*` vers `DocumentText.properties`
avant le redémarrage. Sans cette migration, l’OCR reste désactivé par défaut.

| Paramètre | Défaut | Signification |
| --- | --- | --- |
| pdf.ocr.enabled | false | Utiliser true pour activer la reconnaissance |
| pdf.ocr.embeddedImages.enabled | false | Lire aussi les zones illustrées des pages avec texte natif |
| pdf.ocr.tesseractPath | vide | Répertoire contenant l’exécutable, sinon PATH du service |
| pdf.ocr.tessdataPath | vide | Répertoire des fichiers .traineddata, sinon celui de Tesseract |
| pdf.ocr.languages | fra | Modèles installés, par exemple fra+eng |
| pdf.ocr.maxPages | 20 | Nombre de pages candidates traitées par PDF |
| pdf.ocr.timeoutSeconds | 120 | Budget OCR par PDF en secondes, attente comprise |
| pdf.ocr.maxConcurrent | 1 | Nombre de PDF en reconnaissance simultanée par JVM |
| pdf.ocr.failureThreshold | 3 | Nombre d’échecs consécutifs avant suspension |
| pdf.ocr.retryDelaySeconds | 60 | Délai en secondes avant une tentative de reprise |
| pdf.ocr.cache.maxMiB | 32 | Taille maximale par texte UTF-8 en Mio, zéro pour désactiver la persistance |
| pdf.ocr.cache.revision | 1 | Identifiant à changer pour forcer un nouveau calcul |

Les trois limites de pages, de durée et de concurrence sont ramenées à 1 si elles valent zéro ou moins. Le délai
s’applique aux appels de reconnaissance. Le rendu d’une page en cours peut
finir avant que le dépassement soit détecté. Le budget commence avant la lecture du PDF.
En cas de traitement partiel, consulter le journal de l’indexation avec la clé du
document. Le texte reconnu avant l’erreur reste disponible.

## Comportement en cas de panne

Le lecteur partagé de chaque JVM suspend les nouveaux appels à Tesseract après
trois échecs consécutifs d’initialisation ou de reconnaissance. Un succès, même
sans texte reconnu, remet le compteur à zéro. Une tentative peut lancer plusieurs
processus pour détecter le moteur, charger les langues et lire une image.
Les erreurs de lecture du PDF, du stockage et du rendu ne comptent pas.
Les deux paramètres de suspension ont un minimum de 1.

Pendant la pause, les textes valides restent utilisables. À défaut, seul le
texte natif est indexé sans enregistrer de transcription incomplète. Les traitements
déjà lancés peuvent se terminer. Après le délai, la première image nécessitant
une reconnaissance teste le moteur. Un succès rétablit les appels, un échec
relance le délai. Les documents passés pendant la panne nécessitent une nouvelle
indexation pour retrouver leurs mots OCR.

Si la lecture du stockage échoue, Core tente de relire le PDF. Si le verrou
est indisponible à l’expiration du délai, le texte natif reste indexable.
Une panne de Tesseract laisse disponibles le texte natif et les pages déjà
reconnues. Un PDF illisible peut ne fournir aucun texte, mais la publication
et ses autres pièces jointes restent indexables. Une erreur d’écriture du
fichier dérivé ne supprime pas le texte extrait pour Lucene. Lors de la
prochaine indexation, une extraction incomplète ou absente sera retentée.

## Vérification

1. Déposer un PDF image avec une référence absente des métadonnées. Après indexation,
   la rechercher avec un lecteur autorisé, puis avec un utilisateur sans droit.
2. Vérifier un PDF mixte avec une page native, un scan numéroté et un terme accentué.
   Comparer les empreintes des fichiers avant et après et vérifier les versions.
3. Remplacer puis supprimer la pièce jointe. Contrôler que les anciens termes
   disparaissent après chaque mise à jour de l’index.
4. L’activation ne réindexe aucun fichier existant. Lancer la réindexation habituelle
   du périmètre choisi et vérifier une pièce déposée avant activation.

5. Pour vérifier les images intégrées, choisir un PDF avec du texte natif et
   une capture contenant un mot absent du texte natif, du titre et des métadonnées.
   Rechercher ce mot avant puis après activation et réindexation de l’application.
   Vérifier le fichier et sa publication, ainsi que la conservation du texte natif.

Pour exécuter les tests de Core et de l’API REST avec la locale attendue dès le
démarrage de Java, lancer depuis la racine du dépôt

```sh
JAVA_TOOL_OPTIONS="-Duser.language=fr -Duser.country=FR -Duser.timezone=Europe/Paris" mvn -pl core-web -am package
```

Pour inclure les essais avec le moteur réel, définir OCR_BIN et OCR_DATA avec les
deux répertoires indiqués ci-dessus, puis lancer depuis la racine de Core
`mvn -pl core-web -am -Dtest=DocumentTextTest,PdfOcrTest,PdfIndexSearchTest,PdfOcrCacheTest,OcrResourceTest,ExtractionJobsTest -Dsurefire.failIfNoSpecifiedTests=false test`.

Pour reproduire le test de réindexation dans un index temporaire, préciser aussi
`OCR_SAMPLE` (chemin absolu du PDF illustré), `OCR_TERM` (mot témoin dans
l’image uniquement) et installer les modèles fra et eng. Le fichier reste local.

## Service de texte documentaire

Le service Java `org.silverpeas.core.document.text.DocumentTextExtractionService` est injecté avec `@Inject`. Sa méthode `extract(file)`
accepte un PDF local dont l’appelant a déjà contrôlé l’accès. Il renvoie un
`DocumentText` contenant le texte formaté, les pages et un indicateur de
complétude. L’indexeur et les ressources REST utilisent le même lecteur, les
mêmes empreintes et le même seuil de suspension par JVM.

### API REST

Les chemins suivants sont relatifs à `/silverpeas/services/ocr`. Utiliser une
session Silverpeas authentifiée. Pour une pièce jointe, fournir son identifiant
de document (UUID), et non le numéro de publication. Les droits de consultation
et de téléchargement sont vérifiés sur la dernière version publique.

| Méthode | Chemin | Réponse |
| --- | --- | --- |
| GET | `attachments/{id}?lang=fr&page=8` | JSON de la page 8, pages numérotées à partir de 1 |
| GET | `attachments/{id}/text?lang=fr` | Texte UTF-8, paramètre page facultatif |
| POST | `attachments/{id}/extract?lang=fr` | 202 et identifiant de tâche, URL de suivi dans Location |
| GET | `jobs/{id}` | État réservé au demandeur (pending, running, complete, partial ou failed) |
| POST | `extract` | Corps binaire application/pdf, réponse JSON synchrone |

Sans page, le GET restitue toutes les pages. Le paramètre lang sélectionne la
traduction de la pièce jointe, par défaut la langue de la plateforme. Le GET
peut déclencher l’extraction si le texte persistant est absent ou périmé.
Chaque page fournit number, nativeText, ocrText et text. Le champ complete et
l’en-tête X-Extraction-Complete indiquent si le traitement est complet. Une
page hors limites renvoie 404, un numéro inférieur à 1 renvoie 400.

Les tâches sont locales à la JVM, avec au plus 16 tâches actives et 256 états.
Après traitement, relire la pièce jointe par GET. Aucun texte n’est conservé
dans les états. Pour un PDF envoyé directement, la limite de taille est celle
des dépôts Silverpeas. Le fichier temporaire est supprimé après traitement.
