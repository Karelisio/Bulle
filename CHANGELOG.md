# Changelog

## 0.12.1
**Liquid Glass**
- Volet : le fond reste transparent. Il reprenait l'opacité réglée pour le style Material, et devenait presque noir quand elle était élevée. Liquid Glass a désormais son propre voile (25 % par défaut), réglable au même endroit : réglages du Volet → Opacité du voile.
- Volet : les boutons « modifier les tuiles » et « réglages » de l'en-tête sont aussi en verre.

## 0.12.0
**Nouveau style : Liquid Glass**
- Réglages → Style → Interface : « Material » (par défaut, inchangé) ou « Liquid Glass », avec l'intensité des reflets.
- Volet : tuiles, luminosité, média et notifications en verre. Les bords déforment et renvoient les couleurs de l'écran affiché derrière ; la tuile touchée s'illumine.
- Fond du Volet : l'écran flouté apparaît derrière, même quand le système n'offre pas le flou des fenêtres (MagicOS). Son opacité suit le réglage du Volet et se renforce sur un écran très clair, pour garder le texte lisible.
- Île : bulle en verre sombre ; ouverte, elle reflète l'écran.
- Écrans de Bulle : cartes et barre de navigation en verre sur un fond coloré aux couleurs du thème.
- Les reflets suivent l'inclinaison du téléphone.
- Pour les reflets, Bulle capture l'écran une fois à l'ouverture du Volet ou de l'île. L'image reste en mémoire et est effacée à la fermeture ; rien n'est capturé en style Material. La description du service d'accessibilité le précise.
- Économie d'énergie : ni capture ni capteur, verre simplifié. Contraste élevé : surfaces pleines.

## 0.11.5
**Corrections (audit)**
- Veille : la quitter par Accueil ou ouvrir une autre appli rend la main à l'île, aux Bords, au Volet et au Halo. Ils restaient coupés tant que Veille n'était pas fermée.
- Plein écran : après une oscillation, la détection se met en pause 2 minutes puis reprend. Elle restait coupée jusqu'à la reconnexion du service, et l'île passait par-dessus les vidéos. Seuil relevé pour ne plus réagir à un usage normal.
- Halo écran éteint : le téléphone n'est plus reverrouillé si tu l'as déverrouillé entre-temps ou si un appel arrive.
- Halo : un halo interrompu par l'extinction de l'écran ne se rejoue plus au rallumage ; « nouveau morceau » respecte l'écran éteint et l'économie d'énergie.
- Volet : ses zones ne s'ouvrent plus par-dessus Veille.
- Bords : un geste interrompu (zone désactivée doigt posé) est annulé proprement.

**Batterie**
- Animations de l'île compacte (musique, météo, téléchargements, activités, alertes) à 30 images/s au lieu de 120, figées en économie d'énergie.
- Bords : la fenêtre du retour visuel est retirée après chaque geste.
- Veille lancée à la main sur batterie : l'écran peut de nouveau s'éteindre après 30 minutes.
- Veille désactivée : plus aucune surveillance. Activée : capteur d'orientation plus lent, contrôle périodique seulement en charge.
- Règles automatiques : aucune écoute système sans règle activée.
- Alertes : permissions revérifiées au changement d'appli, plus toutes les 20 s.
- Écran : la position de l'île n'est recalculée que si le sens, la définition ou l'encoche changent.

**Nettoyage**
- Code mort retiré ; expiration des contenus et préparation de l'écran Veille mises en commun.

## 0.11.4
**Publication**
- Chaîne de build commune à toutes les applis : tests, lint et APK vérifiés en parallèle, release publiée sans recompiler.

## 0.11.3
**Volet**
- Retour prédictif : le panneau rétrécit enfin en suivant le geste Retour.
- Zone de déclenchement refusée par le système : plus de fenêtre fantôme laissée à chaque nouvel essai.

**Batterie**
- Détection du plein écran plus légère : une seule lecture des fenêtres par événement, aucune quand l'île est absente.
- Historique du Volet coupé : sa base n'est plus ouverte du tout.
- Journal de l'île : plus de copie des 300 lignes à chaque message quand l'écran Fiabilité est fermé.

**Nettoyage**
- Code mort retiré, bornes du Volet tirées d'une seule source, accès aux services système (point d'accès, sortie audio) mis en commun.
- Lecture d'un réglage via Shizuku : la clé est vérifiée avant la commande, comme pour l'écriture.

## 0.11.2
**Fiabilité (audit)**
- Île : (dés)activer un module, à la main ou par une règle automatique, ne relance plus les autres modules. Le contenu en cours ne se ré-étend plus tout seul et le Halo ne repulse plus.
- Île : si le système refuse la zone tactile au démarrage, Bulle réessaie après 1, 2 et 3 s. L'île n'attend plus son prochain redimensionnement pour redevenir touchable.
- Réactivation de l'accessibilité (bannière du Volet, écran Fiabilité) : le service est toujours recoché, même si le système gèle Bulle pendant la reliaison.
- Changement de launcher ou de clavier pris en compte dès l'allumage suivant de l'écran.
- Diagnostic : la raison de masquage est effacée à l'arrêt du service.

## 0.11.1
**Correction**
- Intégrations : Orbit est de nouveau détectée quand elle est installée (mauvais nom de paquet).

## 0.11.0
**Volet : tuiles façon MagicOS**
- 14 nouvelles tuiles à ajouter depuis l'éditeur (onglet « Ajouter ») : Son, Confort des yeux, Mal des transports, Projection sans fil, Capture vidéo, Mode sombre, Portefeuille, Mode eBook, Boule d'assistance, Contrôle de l'appareil, Économie d'énergie, Atténuation, Minuteur et Enregistreur.
- Son : sonnerie → vibreur → silencieux, icône et libellé selon le mode (l'accès Ne pas déranger est demandé pour le silencieux).
- Mode sombre, Économie d'énergie, Atténuation : bascule réelle avec Shizuku, sinon ouverture du réglage. L'état affiché est relu sur le système.
- Minuteur : ouvre le panneau Minuteur de Bulle dans l'île.
- Portefeuille, Capture vidéo, Contrôle de l'appareil, Enregistreur : ouvrent l'appli installée (Honor, Huawei ou Google) ; tuile masquée si aucune n'est présente.
- Appui long : réglage système de la tuile. Échec d'une action : double vibration sèche.

**Assistant de détection (Shizuku requis)**
- Réglages du Volet → Tuiles MagicOS : retrouve la clé d'une fonction MagicOS (confort des yeux, mode eBook, mal des transports, boule d'assistance) en comparant les réglages avant et après sa bascule dans Android. La tuile l'utilise ensuite pour basculer directement.
- Sans clé ni Shizuku, ces tuiles ouvrent le réglage correspondant.

## 0.10.7
**Correction**
- Sélecteur de sortie intégré : choisir « Ce téléphone » avec des écouteurs connectés ne repasse plus aussitôt sur les écouteurs. Seul un appareil réellement branché ou connecté ensuite reprend le son.

## 0.10.6
**Île : sélecteur de sortie intégré**
- Le bouton de sortie audio des bulles Volume et Média ouvre la liste Material You (téléphone, casque, Bluetooth, USB) directement dans l'île, comme dans le Volet. Sans Shizuku, le sélecteur du système reste utilisé.

## 0.10.5
**Volet : sélecteur de sortie intégré**
- Avec Shizuku, le bouton de sortie audio de la carte média ouvre une liste en Material You sous la carte : téléphone, casque, Bluetooth, USB. L'appareil actuel est coché, un toucher y envoie le son des médias.
- « Autres appareils… » ouvre le sélecteur du système (Cast, appairage). Sans Shizuku, le sélecteur du système reste utilisé.
- Un appareil branché ou connecté ensuite reprend le son, comme le ferait le système.

**Volume**
- Mixeur en Material You : source des touches en couleur principale, autres sources en couleur secondaire, assorties au fond d'écran.

**Corrections**
- L'île n'est plus masquée (« plein écran ») pendant que le sélecteur de sortie du système est ouvert.

## 0.10.4
**Corrections**
- Sortie audio depuis le Volet : l'île n'est plus masquée à l'ouverture du sélecteur (retour au relais refermé aussitôt). Le fond du sélecteur est dessiné par MagicOS.
- Tuiles d'applis sur Honor / MagicOS : le système ignore le toucher via Shizuku ; un toucher ouvre donc l'appli de la tuile ou ses réglages.

**Démarrage et fluidité**
- ML Kit (traduction, scanner QR) initialisé à la première utilisation, plus à chaque démarrage.
- Profil de référence (Baseline Profile) : le code de l'île et du Volet est compilé à l'avance à l'installation.
- Halo : longueurs du contour calculées une seule fois.

**Étude**
- Sélecteur de sortie intégré : à la première ouverture du sélecteur (Shizuku actif), le Journal note ce que le système autorise (lignes « Diagnostic sortie »).

## 0.10.3
**Corrections**
- Sortie audio depuis le Volet : le sélecteur du système n'affiche plus la dernière appli utilisée en fond.
- Tuiles d'applis du Volet (avec Shizuku) : un toucher bascule bien la tuile, même si elle n'est pas dans le volet du système (ajoutée le temps du toucher, puis retirée).

**Fiabilité**
- Journal : la raison des arrêts précédents de Bulle est notée au démarrage (tué par le système ou la surcouche, manque de mémoire, appli figée, plantage).

**Performances**
- Volet : icônes des tuiles et des applis chargées hors du fil principal et gardées en cache (ouverture plus fluide).
- Veille, scène Bulles : plus de dégradé recréé pour chaque bulle à chaque image.

## 0.10.2
**Fiabilité**
- Une erreur dans un module ne fait plus planter toute l'appli (île, Volet, notifications) : elle est notée dans le Journal.
- Au démarrage du service, l'île attend vos réglages : plus d'île ni de modules lancés un instant avec les valeurs par défaut.
- Accès aux notifications délié par le système (MagicOS) : reliaison demandée aussitôt, au lieu d'attendre la surveillance (15 min).
- Réactivation forcée de l'accessibilité terminée avant de rendre la main : le service ne peut plus rester décoché si l'appli est gelée pendant l'opération.
- La surveillance ne recoche plus l'accessibilité si tout est coupé dans Bulle (île, Volet, Halo, Bords, Veille) : un service décoché volontairement le reste.
- Fenêtre de l'île ou zone tactile refusée par le système : nouveaux essais automatiques.
- Retour prédictif (Android 13+) : la touche Retour referme bien un panneau en saisie.

**Corrections**
- Position : la demande d'autorisation s'affiche enfin (position précise + approximative) ; l'approximative suffit.
- Appel manqué avec « Répondre » par message : n'est plus affiché comme un appel qui sonne.
- Power + Volume haut ne déclenche plus de capture d'écran (seul Volume bas + Power).
- Bulle Volume dépliée : reste affichée tant qu'on règle les sources.
- Messages : refermer la vue étendue pendant une réponse ne fait plus disparaître le message aussitôt.
- Règles : les actions des règles déjà vraies ne sont plus rejouées à chaque redémarrage du service.
- Toucher une notification qui parle de « sortie audio » ouvre son appli ; le sélecteur de sortie est réservé aux notifications du système.

**Performances et batterie**
- Écran éteint : les fenêtres de Bulle sont mises en pause (aucune image ni collecte de données).
- Fond liquide de l'île calculé seulement autour des bulles, plus sur toute la fenêtre.
- Couleurs Material You lues une fois par changement de thème, et un seul observateur « Supprimer les animations » pour toute l'appli.
- Veille : heure recalculée à la minute (plus à chaque image), pages seules recomposées chaque seconde, capteur de lumière sans recomposition, économie d'énergie suivie sans relevé périodique.
- Météo : ni localisation ni réseau écran éteint.
- Égaliseur compact sans allocation par image.
- APK : 4 dépendances inutilisées retirées, journaux de debug supprimés en release.

## 0.10.1
**Veille**
- Horloge des scènes habillée selon la scène : lave en dégradé lumineux, heure dans une bulle irisée qui flotte, aurore fine qui scintille, horloge qui tangue sur les vagues, chiffres stellaires entourés d'étoiles.
- Transitions de coin en coin propres à chaque scène : la lave fond et goutte puis renaît en rebondissant, la bulle éclate et se regonfle, l'aurore s'estompe en s'étirant, la vague l'engloutit (ronds dans l'eau) puis la fait remonter, la constellation se désagrège en particules qui volent jusqu'au coin suivant.
- Points de pagination effacés 3 s après l'ouverture ou un changement de page (anti-marquage OLED) ; ils réapparaissent en balayant.
- Entrée plus rapide : délai par défaut ramené à 2 s (réglable), bascule à l'horizontale détectée plus vite (capteur actif seulement en charge), animation d'ouverture plus vive.
- Sortie plus rapide : l'écran redevient l'île dès qu'on redresse le téléphone ou qu'on le débranche ; fermeture confirmée en 0,8 s (au lieu de 2 s), et Veille revient si on le repose entre-temps.
- Si le système passe devant Veille (écran de verrouillage remonté par une notification prioritaire en Ne pas déranger, souvent en portrait), Veille repasse devant toute seule en une demi-seconde. Jamais écran éteint, après Accueil ou Récents, ou si une autre appli a été ouverte ; au plus 3 fois par minute. Noté dans le Journal.

## 0.10.0
**Veille : scènes animées**
- Nouvelle page « Scène animée » en plein écran, et widget « Scène animée » à placer dans un panneau de n'importe quelle page (vue scindée).
- Six scènes : Lave (gouttes liquides qui fusionnent et se séparent), Bulles de savon (irisées, elles montent et éclatent), Aurore (rideaux de lumière et étoiles qui scintillent), Vagues (amples et rythmées quand la musique joue, lentes sinon), Constellation (points reliés, étoile filante), Horloge liquide (les chiffres fondent et se reforment à chaque minute).
- Couleurs : Material You, pochette en cours, Océan, Couchant, Forêt ou Gris. Vitesse et densité réglables, rotation automatique des scènes (toutes les 5 à 60 min).
- Horloge discrète par-dessus, qui change de coin toutes les 5 minutes (anti-marquage OLED) ; mode nuit rouge appliqué.
- Une notification fait partir de l'île une onde de la couleur de l'icône de l'appli, et la scène pulse.
- Mode éco : 30 images/s et moins d'éléments en économie d'énergie ; animation arrêtée hors écran, ralentie si les animations système sont coupées.
- Réglages › Veille › Scène animée (avec aperçu en direct), aussi depuis le crayon de la page.

**Accueil**
- Tableau de bord : Halo, Bords, Veille et Volet en tuiles (actif, coupé, ou activé mais arrêté), avec interrupteur et accès aux réglages ; profils en un toucher.
- Assistant « Je veux… » (musique, notifications, horloge de chevet, gestes) : active et règle les bons modules d'un coup, sans rien couper.
- Un module activé mais inutilisé depuis 7 jours est proposé à la désactivation (« Garder » repousse la question d'un mois).

**Qualité**
- Moins de travail en fond : la vérification des barres de progression figées ne tourne que lorsqu'il y en a.
- Code de l'île, des réglages du Volet et des widgets de Veille découpé en fichiers plus petits.
- CI plus rapide : un seul run par commit (pull request, ou main pour la release) au lieu de deux, tests répartis sur plusieurs processus, compilation en parallèle.
- Tests des scènes : chacune se dessine, en plein écran, en vue scindée et en mode nuit.

## 0.9.6
**Volet**
- En-tête : l'heure et les boutons sur une ligne, la date et la batterie sur toute la largeur en dessous — plus rien ne passe à la ligne (« 71 % » se coupait). Heure réduite avec une grande police système.
- Batterie : icône qui suit le niveau réel ; un appui ouvre l'utilisation de la batterie. Date : un appui ouvre l'agenda du jour. Heure : appui long pour les réveils.
- Applis en fond : point rouge sur la pastille quand une nouvelle appli démarre ; « depuis 2 h » sous chaque appli ; bouton pour ne plus afficher une appli (liste réglable dans les réglages du Volet, « Tout réafficher ») ; « Tout arrêter » avec Shizuku (musique et appel épargnés) ; appui long sur une appli pour ouvrir sa fiche (batterie, forcer l'arrêt).

**Île et alertes**
- Alertes dépliées : bouton « Ne plus montrer » qui coupe ce type d'alerte (réactivable dans Contenus › Alertes).
- Mode éco : pendant l'économie d'énergie, aucun halo (réglable) et pas de goutte sur les Bords.

**Fiabilité**
- Accueil : carte « Modules » d'auto-test (Halo ou Bords activés mais arrêtés, autorisations manquantes de Veille ou du Volet), avec un bouton pour corriger.
- « Envoyer un rapport » (Journal de l'île) : version, appareil, état des services et modules, journal — sans données personnelles.
- Alerte « service coupé » : bouton « Réactiver » en un toucher quand la réactivation automatique (adb) ou Shizuku est disponible.

**Sauvegarde**
- Chaque sauvegarde automatique peut aussi être copiée dans un dossier choisi (Drive, carte SD…), un fichier par jour.

**Veille**
- Une notification (message…) ne referme plus Veille ni ne la remet en portrait : seuls le débranchement ou le retour à la verticale (stable 2 s) la ferment. Si une notification interrompt l'économiseur d'écran, l'activité Veille reprend le relais.
- Musique coupée à l'ouverture de Veille (lecteur qui se met en pause quand Veille passe devant) : relancée automatiquement, une fois, si tu n'as pas touché les commandes (noté dans le Journal avec le lecteur concerné).
- Nouveau widget « Compte à rebours » (J-12, emoji et couleur de l'événement).
- Activation par horaire : en charge dans la plage choisie, Veille s'active même si le téléphone n'est pas à l'horizontale.

**Nouveautés**
- Île : plusieurs contenus à la fois (musique, minuteur, navigation…) — île dépliée, balayer de côté pour passer de l'un à l'autre, avec des points de pagination. Nouvelles actions de geste « Contenu suivant / précédent » pour l'île repliée. Un appel ou une alerte plus importante passe toujours devant.
- Profils (Réglages › Profils) : Travail, Nuit, Jeu, ou les tiens ; chacun active / coupe d'un coup l'île, le Halo, les Bords, le Volet, Veille, les alertes et les vibrations. « Depuis l'état actuel » crée un profil de la configuration du moment. Applicable par un geste, les Bords ou une règle (« Quand… appliquer le profil »).
- Recherche dans les réglages : champ en haut de l'onglet Réglages, qui trouve n'importe quel écran (« hauteur paysage » → Volet, « goutte » → Bords, « adb » → Fiabilité…).
- Fiabilité › Performance (24 h) : mémoire moyenne et maximale de Bulle (courbe), temps processeur, baisse de batterie du téléphone hors charge ; une mesure toutes les 15 min, aussi dans « Envoyer un rapport ».

**Qualité**
- Tests de rendu sur petit écran, grande police et paysage pour l'en-tête du Volet, l'accueil, Fiabilité et Sauvegarde.

## 0.9.5
- Volet : pastille des applis en fond à l'échelle des boutons ronds de l'en-tête (même hauteur, à côté du crayon), icône Android et nombre bien lisibles.

## 0.9.4
- Volet : la pastille des applis en fond devient un petit Android suivi du nombre (le texte « n actives » se superposait).
- Volet : avec Shizuku, la liste montre toutes les applis qui ont un service en cours, même sans notification ; sans Shizuku, une note explique qu'Android n'en montre qu'une partie.

## 0.9.3
- Volet : pastille « n actives » dans l'en-tête, comme celle de MagicOS ; au toucher, la liste des applis qui tournent en fond (Ouvrir, Gérer, ou Arrêter avec Shizuku).
- Alerte « Volume multimédia » dépliée : toutes les sources de volume (média, sonnerie, notifications, alarme…) avec leurs curseurs, comme la bulle Volume, au lieu d'une seule barre. Elle reste ouverte tant qu'on règle, puis se referme quelques secondes après.

## 0.9.2
- Île : une barre de progression figée (appli qui a fini sans retirer sa notification ni envoyer 100 %, comme une mise à jour lancée depuis Vigie) disparaît au bout de 3 minutes sans avancer ; elle revient si elle repart. Via l'API d'intégration, une progression terminée part au bout de 4 s, et une progression sans nouvelles au bout de 5 min.
- Fiabilité : bouton « Accorder via Shizuku » pour la réactivation automatique de l'accessibilité (sans PC ni adb).
- Volume sur l'île : la capture d'écran (Power + volume) ne change plus le volume. Power pressé juste avant le volume : la touche est laissée au système ; juste après : le cran est annulé et la capture est prise. Noté dans le Journal (« Volume : Power + volume »).

## 0.9.1
**Halo**
- Caméra mieux intégrée : par défaut, le trait jaillit de chaque côté de la caméra au lieu de faire un grand détour dessous. Autres choix : contourner au plus près (écart réglable) ou ignorer la caméra.
- Animation signature refaite : plus fluide (la lueur n'est plus floutée par le processeur à chaque image, ce qui faisait saccader), traînée continue, rencontre plus douce, éclat de bulles réglable (oui / non, taille).
- Vague : un trait continu, on ne voit plus les points.
- Nouveaux réglages : longueur de la traînée, lueur, sens (des deux côtés, horaire, antihoraire), départ (caméra ou bas de l'écran), seconde couleur pour un dégradé.

**Bords**
- Choix « Une longue barre » ou « Deux petites » par bord. En barre unique, la zone peut prendre toute la longueur (interrupteur « Toute la longueur »).

**Veille**
- Pages à composer soi-même : pour chaque page, choisir les widgets des panneaux gauche et droit (horloge, date, météo, rendez-vous, batteries, minuteur / activité en cours, musique, paroles, file d'attente, photos, Écho), les réordonner, régler la largeur des panneaux, avec aperçu en direct ; « Revenir à la composition d'origine » à tout moment.
- Musique : barre de lecture qu'on fait glisser, reculer / avancer de 10 s, morceau précédent / suivant toujours visibles (les commandes ne sont plus rognées), et la file d'attente du lecteur avec saut direct à un titre.

## 0.9.0
Trois nouveaux modules, qui vivent dans le service de l'île (aucun nouveau service).

**Halo — bords lumineux**
- À chaque notification, un halo fait le tour de l'écran en suivant ses vrais coins arrondis et en contournant la caméra.
- Animation signature : le halo part de la caméra, se sépare en deux traits qui se rejoignent en bas dans un éclat de bulles irisées. Autres styles : trait, pulsation, vague, dégradé tournant, étincelles. Réglages : épaisseur, durée, passages, intensité, vitesse, avec aperçu en direct.
- Couleur : icône de l'appli, pochette pour la musique (option : halo au changement de morceau), Material You, couleur fixe ou couleur par appli. Écho : rose pulsé au rythme du cœur.
- Filtres : toutes les applis ou une liste, conversations seulement, silencieuses et en cours ignorées, coupé en Ne pas déranger, jamais en plein écran ni dans les applis masquées.
- Synchronisé avec l'île : il démarre quand elle gonfle, sans vibration en double.
- Écran éteint (option, coupée par défaut) : halo sur noir pur puis l'écran se rééteint, avec un nombre maximal de réveils par heure.
- Halo de charge : un trait vert monte le long des bords jusqu'au pourcentage au branchement.

**Bords — gestes sur les bords**
- Zones invisibles sur les bords gauche et droit (et, en option, sur leur moitié basse) : position, longueur et épaisseur (8 à 24 dp) réglables, zones affichées en couleur pendant le réglage.
- Gestes : glisser vers le haut / le bas le long du bord, double toucher, appui long, et en option glisser vers l'intérieur avec maintien (avec avertissement). Toutes les actions de geste, plus « Ouvrir le Volet », « Lancer Veille » et « Halo de test ».
- Geste Retour d'Android préservé par défaut ; zones courtes (tiers supérieur), jamais sur la bande du Volet, la barre d'état ou la barre de navigation.
- Mode curseur : luminosité ou volume réglé en continu, jauge Material You qui suit le doigt, crans haptiques.
- Goutte liquide sous le doigt (même shader que la scission de l'île), vibration à la validation. Masquage comme l'île et désactivation appli par appli.

**Veille — mode StandBy**
- En charge à l'horizontale (téléphone verrouillé ou sur l'accueil) : grande horloge, widgets, musique, photos ou Écho, en plein écran. Économiseur d'écran Android quand le système le propose, sinon activité de secours qui se ferme au débranchement ou à la verticale.
- Pages à balayer, deux panneaux qui défilent verticalement : horloges (numérique géante, analogique, en toutes lettres, à volets), météo, prochain rendez-vous, batteries du téléphone et des écouteurs, minuteur ; pochette qui respire, paroles synchronisées et sortie audio ; diaporama d'un album avec effet Ken Burns ; cœur d'Écho.
- Mode nuit automatique (horaires ou pièce sombre) : rouge monochrome très sombre, luminosité au minimum, pixels décalés chaque minute.
- Notifications en cartes discrètes ; une activité en cours (minuteur, navigation, livraison) prend la place d'un panneau.
- Animation signature : l'île descend de la caméra, gonfle jusqu'à remplir l'écran et devient l'horloge ; l'inverse à la sortie.
- Réglages : délai, pages et ordre, album, horaires du mode nuit, chargeurs (filaire, sans fil).

**Autour**
- Autorisations : « Afficher sur l'écran de verrouillage » et « Fenêtres pop-up en arrière-plan » (MagicOS), vérifiées dès que Veille ou le Halo s'affichent ; accès aux photos demandé seulement pour la page Photos.
- Fiabilité : tests « Déclencher un halo », « Afficher les zones de bord », « Lancer Veille » ; filtres Halo, Bords et Veille dans le Journal de l'île.
- Tuiles Halo, Bords et Veille dans le Volet et dans les Réglages rapides (appui long : leurs réglages).
- « Réduire les animations » respecté : halo statique, pas de goutte, fondu simple pour Veille.
- Volet : hauteur des zones de déclenchement réglable à part en paysage (fine par défaut, ou coupée) — les commandes du haut d'une vidéo (YouTube…) restent accessibles.

## 0.8.19
- Bulle Média : file d'attente repensée.
  - Aperçu discret « Ensuite : titre — artiste » sous la barre de progression : toucher = lire ce titre, appui long = ouvrir la file.
  - Onglets « Paroles | File » : la file (20 titres, numérotés, défilante) prend la place des paroles seulement quand on la choisit. En mode paroles, pas d'onglets : les paroles gardent toute la place.

## 0.8.18
- Bulle « Bluetooth connecté » : ne s'affiche plus en boucle. Elle n'apparaît que si la connexion tient (4 s), un même appareil n'est pas réannoncé avant 30 min (sauf vraie reconnexion après 2 min de déconnexion), et les appareils sans type connu sont ignorés. Les connexions éclair sont notées dans le Journal.

## 0.8.17
- Paysage : changer le volume affiche une fine jauge le long de la caméra (la bulle reste invisible).
- Journal de l'île : les 50 dernières lignes sont conservées après un redémarrage (marquées « ↩ »).
- Tuile « Point d'accès » : appui long (avec Shizuku) → mini-panneau avec le nom du réseau et le nombre d'appareils connectés.
- Bulle Média dépliée : file d'attente « À suivre » repliée sous les commandes (masquée en mode paroles), toucher = lire ce titre.
- Volet : les notifications silencieuses d'une même appli sont réunies en une seule pile.
- Retour haptique sur le curseur de la zone paysage et sur les filtres du journal.

## 0.8.16
- Masquage › paysage : aperçu de la zone tactile invisible autour de la caméra, avec un curseur pour l'agrandir (0 à 24 dp) ; interrupteur « Ouvrir les appels en paysage ».
- Fiabilité › Journal de l'île : filtres Île / Volet / Sortie audio / Shizuku et bouton Partager.
- Volet : « Masquer dans Bulle » dans le menu d'une notification (appui long) ; réglages du Volet : « Notifications masquées dans Bulle » avec « Tout réafficher ».
- Bulle Volume : nom de la sortie audio courante affiché, mis à jour en direct.
- Bulles Volume et Média : appui long sur le bouton de sortie → réglages Bluetooth.

## 0.8.15
- Paysage : seuls les appels ouvrent la carte d'eux-mêmes (plus d'alertes ni de notifications par-dessus une vidéo ou un jeu).
- Volet : les notifications masquées dans Bulle le restent après un redémarrage du téléphone ou de l'appli.
- Tuile « Point d'accès » : état réel affiché dès l'ouverture du Volet (lu via Shizuku).
- Fluidité : la fenêtre d'affichage de l'île reprend sa taille une fois la carte refermée (moins de mémoire).
- Journal de l'île : les lignes de diagnostic des touchers sont retirées.

## 0.8.14
- Paysage : la bulle n'est plus jamais visible en compact (vidéo, jeu) ; la zone autour de la caméra reste active et un toucher ouvre la carte.
- Sortie audio : le sélecteur du système s'ouvre aussi quand Bulle n'est pas au premier plan (relais invisible) — depuis la bulle Volume, le Volet et la notification « Changement de périphérique audio ».
- Bulle Média dépliée : nouveau bouton de choix de la sortie audio (casque, enceinte Bluetooth…).
- Notification « Changement de périphérique audio » de Honor (service audio com.hihonor.imedia.sws) reconnue.

## 0.8.13
- Paysage (caméra sur le côté) : la bulle devient verticale et épouse la caméra — compacte allongée le long du bord, contenu tourné comme en portrait ; la carte dépliée est centrée verticalement sur la caméra, s'ouvre vers l'intérieur, ne sort jamais de l'écran (elle défile si besoin) et sa zone tactile la couvre entièrement. Portrait inchangé.
- Volet, tuile « Point d'accès Wi-Fi » : avec Shizuku, bascule réellement le point d'accès (service de partage du système, nom et mot de passe enregistrés conservés) ; sans Shizuku, ouvre l'écran du point d'accès au lieu des Paramètres généraux.
- Volet, notifications que le système refuse d'effacer (services de premier plan, « en cours ») : elles se balaient et restent masquées dans Bulle, avec un bandeau « Désactiver ces notifications » / « Réafficher ».
- Notification « Changement de périphérique audio » mieux reconnue (espaces insécables, pluriels, texte développé).
- Journal de l'île : effacements de notifications (clé, drapeaux, listener, retrait reçu ou refus), touchers sur l'île dépliée (zone tactile, contenu atteint), tuiles basculées via Shizuku.

## 0.8.12
- Volet : la notification « Changement de périphérique audio » (sans action propre) ouvre bien le choix de la sortie audio au toucher.
- Journal de l'île : boutons de sortie audio / panneau du système et ouvertures de notifications notés, pour diagnostiquer.

## 0.8.11
- Volume sur l'île : nouveau bouton « Panneau du système » dans la vue étendue — ouvre le panneau de volume de MagicOS (volume par appli).

## 0.8.10
- Volet, éditeur de tuiles : la zone d'édition prend toute la hauteur et défile (longue liste de tuiles d'applis).
- Sortie audio : le sélecteur système de sortie (MediaRouter2) est essayé en premier, puis le panneau de Paramètres, puis SystemUI — depuis la bulle Volume et la carte média ; chaque essai est noté dans le Journal de l'île.
- Notification « Changement de périphérique audio » : un toucher ouvre le choix de la sortie audio.

## 0.8.9
- Volet, fluidité : une notification balayée sort aussitôt et celles du dessous remontent au ressort ; « Tout effacer » en cascade ; ouverture plus fluide (liste préparée hors du fil principal, icônes en cache).
- Volet, taille des cartes (nouvelle section des réglages) : densité Compacte / Normale / Aérée, taille du texte (80–120 %), arrondi, nombre de lignes en replié, aperçu en direct ; aussi pour la carte média.
- Conversations plus compactes : un seul avatar en 1-à-1 (avec la pastille de l'appli), nom · appli · heure sur une ligne ; texte sans bulle en Compacte.

## 0.8.8
- Paysage natif revu : la bulle reste autour de la caméra (sur le côté de l'écran), invisible au repos mais active, et s'ouvre depuis la caméra vers l'intérieur de l'écran.

## 0.8.7
- Volet, éditeur de tuiles : deux onglets « Mes tuiles » / « Ajouter (n) » — les tuiles des applis (et système) à ajouter sont accessibles sans faire défiler toute la grille.
- Journal : un plantage n'est affiché qu'une fois, avec sa date et la version (l'ancien plantage du Volet réapparaissait à chaque démarrage).

## 0.8.6
- Volet, tuiles des applis : découverte élargie (déclaration explicite pour MagicOS, tuiles activées à l'exécution prises en compte) ; l'éditeur indique « Recherche… » puis, si rien n'est trouvé, le nombre de services détectés (aussi noté dans le Journal de l'île).

## 0.8.5
- Gestes « Notifications » et « Réglages rapides » : ouvrent le Volet de Bulle quand il est activé (sinon celui du système).
- Volet en paysage : deux colonnes (en-tête compact, petites tuiles et luminosité à gauche ; média et notifications à droite).
- Volet : tuiles Réglages rapides des applis (section « Applis » de l'éditeur) — avec Shizuku, un toucher les active vraiment ; sinon, ouvre leurs réglages ou l'appli.
- Volet : les notifications silencieuses (et celles des services de premier plan non permanentes) se suppriment, y compris avec « Tout effacer ».
- Volet : plus de trou entre la bulle et les zones de déclenchement (bords de l'écran couverts, hauteur minimale = barre d'état) — on ne retombe plus sur le volet système en partant près de la bulle.
- Deck : les raccourcis bascules (Wi-Fi, Bluetooth, rotation, lampe, économie d'énergie, mode focus, silencieux) montrent s'ils sont activés (pastille colorée) ou non, mis à jour en direct.

## 0.8.4
- Deck : les outils qui ouvrent un autre écran (scanner QR, enregistreur, mémo, applis, réglages, capture d'écran…) referment d'abord le Deck ; les réglages instantanés (lampe, volume, média…) le laissent ouvert.
- Deck : les raccourcis se réordonnent aussi en glissant (appui long sur la poignée, ou « Monter / Descendre » avec TalkBack), comme les favoris et les widgets.

## 0.8.3
- Volet : correction du plantage à l'ouverture (animation lancée sans horloge d'images).
- Karaoké : après l'affichage des paroles, Bulle cherche en arrière-plan une version synchronisée mot à mot sur LRCLIB ; si elle existe, elle remplace l'estimation (aucune attente en plus, gardée en cache).

## 0.8.2
- Diagnostic : en cas de plantage, la trace de l'erreur est gardée sur le téléphone (jamais envoyée) et apparaît au redémarrage dans Réglages › Fiabilité › Journal de l'île (bouton Copier).
- Volet : test d'ouverture complet ajouté (fenêtre, demi-ouverture, ouverture complète, fermeture).

## 0.8.1
- Mise en veille : le Deck, les panneaux et les bulles dépliées se referment quand l'écran s'éteint.
- Paysage : nouveau mode paysage natif (activé par défaut) — la bulle reste active en haut au centre, même en plein écran (vidéo, jeu). Réglable dans Masquage.
- Messages : l'état de verrouillage est relu à chaque message (un déverrouillage manqué laissait le contenu masqué) ; chaque message est noté dans le Journal de l'île (appli, verrouillé, contenu) pour diagnostiquer.

## 0.8.0
Outils sur l'île (V3)
- **Recherche étendue** (panneau de recherche) : calculatrice, conversions d'unités, devises (taux BCE, utilisables hors ligne), contacts, raccourcis vers les Réglages.
- **Traduction du presse-papiers hors ligne** (nouvelle action de geste « Traduire le presse-papiers ») : langue détectée automatiquement, modèles téléchargés à la demande en Wi-Fi.
- **Scanner QR** (action de geste) : liens, Wi-Fi, contacts, téléphone, e-mail, lieux — résultat directement dans l'île.
- **Mémo vocal** (action de geste) : enregistrement avec chrono et niveau sonore dans l'île, liste des mémos (lecture, renommer, partager).
- **Enregistreur d'écran** (action de geste) : point rouge et chrono dans l'île, vidéo dans Films/Bulle.
- **Compte à rebours** vers tes événements (anniversaires, voyages) : « J-12 » au repos, confettis le jour J, rappel la veille.
- **Temps d'écran** (désactivé par défaut) : temps du jour, top des applis, rappel de pause, limites par appli.
- **Mode focus** : seulement l'essentiel dans l'île selon un créneau, des applis, une règle ou un geste ; le reste revient à la fin.

Personnalisation avancée (V5)
- **Packs de styles** : 8 styles intégrés, « Mes styles », partage par QR code, fichier ou texte.
- **Animations d'entrée** au choix pour chaque type de contenu.
- **Vibrations et sons** propres à chaque alerte (8 motifs, sons originaux ou système), aussi pour Écho.
- **Accessibilité** : île lisible et pilotable avec TalkBack (résumé, actions, annonces réglables), textes agrandis respectés, contraste élevé (suit le réglage système), écran Réglages › Accessibilité.
- **Règles avancées** : batterie, appareil Bluetooth précis, thème sombre, lieu, écran verrouillé, appel en cours, jours ; conditions ET/OU/PAS ; plusieurs actions ; activer/désactiver un module.

Deck
- Barre de recherche intégrée en haut du Deck (applis, calculs, conversions, devises, contacts, réglages), désactivable.
- Favoris et widgets réordonnables dans chaque onglet : appui long sur la poignée puis glisser (ou « Monter / Descendre » avec TalkBack).

Corrections
- Volume : maintenir une touche volume fait de nouveau monter ou descendre le son en continu.
- Karaoké : sans paroles mot à mot, le remplissage avance mot par mot selon les syllabes (au lieu de suivre la ligne lettre par lettre), sans ralentir la recherche des paroles.

Divers
- APK optimisé pour les téléphones ARM 64 bits, bibliothèques natives compressées.

## 0.6.0
Nouveautés (V2)
- **Messages** : un nouveau message s'affiche dans l'île (avatar, nom, début du message) ; vue étendue avec les derniers messages, **réponse rapide** au clavier, réponses suggérées, « Marquer comme lu » et « Ouvrir ». Pas d'expiration pendant la saisie ; contenu masqué quand le téléphone est verrouillé.
- **Paroles plein écran « karaoké »** depuis la carte musique : très grandes paroles synchronisées remplies au fil du chant (mot à mot si le fichier le permet), fond aux couleurs de la pochette, toucher une ligne pour y aller, écran gardé allumé, fermeture en glissant vers le bas. L'île se masque pendant cette vue.
- **Visualiseur audio réel** (option dans Musique, désactivé par défaut) : l'égaliseur et une onde suivent le vrai son. Demande l'accès au micro à l'activation — rien n'est enregistré ni envoyé ; repli automatique sur l'animation simulée si indisponible.
- **Réseau** (désactivé par défaut) : débit ↓/↑ dans l'île pendant un gros transfert, vue étendue avec graphe des 60 dernières secondes, type de connexion et consommation du jour Wi-Fi / mobile (sans permission spéciale).
- **Batterie détaillée** (désactivé par défaut) : pendant la charge, temps jusqu'à la charge complète ; vue étendue avec autonomie estimée, température, tension, santé, puissance de charge et batteries des montres et écouteurs Bluetooth.

## 0.5.0
Écosystème Karelisio (V4)
- **API d'intégration** : les applis autorisées (même signature ou certificat déclaré) affichent leurs propres contenus dans l'île par simple broadcast — modèles standard, progression, compte à rebours, chronomètre, liste, statut, cœur et respiration. Documentation : `docs/INTEGRATION.md`.
- Nouvel écran **Applis connectées** (Contenus) : autoriser ou bloquer chaque appli, voir et fermer ses contenus, bouton « Tester » qui enchaîne tous les modèles.
- Préréglages pour les applis Karelisio (couleurs, modèles, priorités).
- Trois nouvelles actions de geste : « Envoyer un pense-à-toi » (Écho), « Envie de fumer » (Exit, ouvre un exercice de respiration guidé 4-7-8 même sans l'appli), « Prix du carburant » (Réserve).

Corrections
- Volume : l'île ne se replie plus pendant qu'on fait glisser un curseur ni juste après.

## 0.4.1
- Paroles : décalage de synchronisation réglable pour chaque sortie audio (casque Bluetooth, filaire, haut-parleur), directement dans la carte avec − / + ; paroles plus grandes et plus lisibles, taille du texte et nombre de lignes visibles réglables, « mode paroles » qui leur laisse toute la place.
- Téléchargements : tous les téléchargements en cours réunis dans l'île, avec leurs pourcentages ; l'île ne se replie plus quand le téléchargement au premier plan change.
- Volume : la vue étendue affiche un curseur par source disponible (appel, média avec l'appli qui joue, sonnerie, notifications, alarme).
- Île vide invisible mais toujours touchable (toucher, appui long pour le Deck, glissements) — réglable dans Style.
- Recherche d'applis (depuis le Deck ou un geste) : ne se ferme plus quand on tape une lettre.

## 0.4.0
Nouveaux modules
- **Agenda** : prochain rendez-vous, rappel quelques minutes avant avec compte à rebours, boutons Itinéraire et Ouvrir, temps restant pendant l'événement.
- **Météo** (Open-Meteo, sans compte) : alerte « pluie dans N min », température au repos en option, position approximative ou ville choisie, cache hors ligne.
- **Minuteur / Pomodoro** lancé depuis l'île (nouvelle action de geste « Minuteur ») : anneau de progression, phases travail/pause enchaînées, vibration et son en fin de phase.
- **Volume sur l'île** (désactivé par défaut) : les touches volume affichent un curseur sur l'île à la place du panneau système, choix du flux et de la sortie audio.

Améliorations et corrections
- Alertes : une permission accordée après coup démarre l'alerte sans la recocher ; un seul message en branchant un ordinateur (USB + charge) ; heure de l'alarme qui avance.
- Appels : la durée ne repart plus de zéro quand l'appli reconstruit sa notification.
- Seconde ligne compacte remplie (artiste, étape suivante, état de l'appel) ; tailles de texte qui suivent le réglage de l'île ; interrupteur « Retour haptique » respecté partout (île, modules, Volet).
- Volet : grille de tuiles en pages au-delà de 8, plage de luminosité réelle de l'appareil, un second doigt ne fait plus sauter le volet.
- Sauvegarde : import vérifié (valeurs bornées), widgets et favoris du Deck absents de l'appareil retirés avec un message.
- Fiabilité : l'alerte balayée ne sonne plus à chaque contrôle (pas avant 12 h sauf problème différent).

## 0.3.1
- Scintillement : nouveau « rendu stable ». L'île est dessinée dans une fenêtre fixe qui n'est plus jamais redimensionnée pendant les animations ; une petite zone tactile invisible la suit pour les touchers (désactivable dans Style).
- Taille : largeur maximale réglable en compact et pour la carte étendue (Style › Taille). Une alerte large (5G…) ne prend plus tout le haut de l'écran.
- Paroles : pendant un morceau avec paroles synchronisées, l'île reste affichée même en plein écran ou dans une appli exclue, et la carte des paroles ne se ferme plus au toucher extérieur (réglables dans Musique).
- Masquage : l'écran d'accueil ne masque plus l'île (« Jamais sur l'écran d'accueil »), et une liste d'applis où le plein écran ne la masque jamais.

## 0.3.0
- Appli : nouvelle navigation à onglets (Accueil, Style, Contenus, Réglages) avec une barre flottante Material 3 Expressive qui suit au ressort.
- Alertes : chaque alerte se personnalise (icône, couleur, animation d'entrée, durée) avec un aperçu animé ; écran rangé par catégories avec compteurs « n sur m activées ».
- Nouvelles alertes (désactivées par défaut) : perte et retour du réseau mobile, 5G, VPN, point d'accès, mode silencieux/vibreur/sonnerie, volume média, câble USB et accessoires, caméra et micro utilisés (pastilles verte et orange).
- Île : sens d'ouverture (centré, vers la gauche, vers la droite), angles lissés façon « squircle », typographie (police, taille, défilement des textes longs, seconde ligne compacte), style d'animation « Accentué », interrupteurs flou et retour haptique, réglage fin au pixel avec appui maintenu.

## 0.2.2
- Île : correction du scintillement. La détection du plein écran ignorait mal les changements des propres fenêtres de Bulle et pouvait masquer puis réafficher l'île en boucle. Elle ignore maintenant ces changements, ne masque l'île qu'après deux contrôles espacés, et se coupe d'elle-même si elle oscille encore (l'île reste alors affichée).
- Nouveau « Journal de l'île » dans Réglages › Fiabilité : apparitions, masquages et leur raison, mises à jour de la fenêtre (en mémoire uniquement), à copier pour diagnostiquer un problème d'affichage.

## 0.2.1
Version de correctifs issue d'une relecture complète de l'appli.

- Île : cycle de vie du service fiabilisé (plus de fenêtre orpheline ni de doublon à la reconnexion), la fenêtre suit un déplacement de l'île, échange des bulles dès le premier toucher, moins de recompositions pendant les animations, lampe torche correcte au premier geste, tuile Réglages rapides qui ne désactive plus l'île en la réactivant, l'île ne réapparaît plus à l'ouverture du clavier dans une appli masquée.
- Réglages : une valeur inconnue (version plus récente, sauvegarde) ne réinitialise plus tous les réglages ; curseurs Style et Position fluides (écritures regroupées).
- Volet : réponse directe visible au-dessus du clavier, plus de résumé de groupe en double, « Tout effacer » complet, mise en avant depuis l'île appliquée une seule fois, zones de réglage plus teintées après Accueil, volet refermé au verrouillage, alerte de fiabilité sur Android 12 et sans fausse alerte au démarrage, historique sans doublons, commandes Shizuku avec délai maximal.
- Contenus : un minuteur n'apparaît plus aussi comme alarme qui sonne, paroles trouvées pour les morceaux sans album, ouverture des notifications sur Android 16, fuite de l'écoute des sessions média corrigée.
- Appli : catalogue d'applis mis à jour à l'installation/désinstallation, widgets du Deck plus robustes (rotation, configuration, suppression), règle de nuit qui ne se déclenche plus au démarrage, mise à jour in-app qui ne reste plus bloquée après annulation, plusieurs plantages évités sur les surcouches sans certains écrans système.
- Fiabilité : réactivation forcée de l'accessibilité plus sûre, pas de reliaison forcée pendant le démarrage.

## 0.2.0
Nouveau module **Volet** : un volet de notifications et de réglages rapides Material You qui remplace visuellement celui de MagicOS, sans root (désactivé par défaut, à activer dans Réglages › Volet).

- Ouverture en glissant depuis le haut de l'écran : à gauche les notifications, à droite les réglages rapides (répartition configurable). Le volet suit le doigt, s'arrête à demi puis s'ouvre en entier au second glissement ; fermeture en glissant vers le haut, par Retour (prédictif) ou en touchant à côté.
- Notifications reconstruites en natif : texte, grande image, conversations avec avatars, listes, progression ; groupes par appli repliables, sections Conversations / Alertes / Silencieuses, réponse directe, balayage pour effacer, répétition, réglages du canal, « Tout effacer », contenu masqué sur l'écran verrouillé.
- Carte média aux couleurs de la pochette, barre ondulée, choix de la sortie audio.
- Réglages rapides en grille M3 Expressive réorganisable, morphing des tuiles, curseur de luminosité épais ; Shizuku facultatif pour basculer Wi-Fi, données, NFC et mode avion.
- Fond flouté (si le système le permet), cascade des cartes, haptique subtile.
- Appui long sur un contenu de l'île issu d'une notification : ouvre le Volet dessus.
- Historique des notifications sur 7 jours (facultatif), alertes de fiabilité si MagicOS coupe un service, nouvelles pages d'autorisation.

Correctifs : île plus stable (anti-rebond du plein écran, détection via la liste des fenêtres), taille réglable plus petite.

## 0.1.0
Première version de Bulle : une Dynamic Island pour Android, 100 % locale.

- L'île calée automatiquement sur le trou de caméra, avec réglage fin, taille, forme (pilule, goutte, arrondie), couleur, contour et ombre.
- Gonflement au ressort, scission liquide de la bulle secondaire, éclat de bulles irisées aux alertes, reflet irisé au changement de contenu.
- Musique : pochette qui respire, égaliseur coloré, scrubber ondulé, lecture/pause en morphing, paroles synchronisées (LRCLIB en option).
- Activités en cours : minuteurs, chronos, navigation, livraisons, VTC, téléchargements.
- Appels entrants et en cours (décrocher, raccrocher, durée).
- Alertes système activables une à une, et le cœur pulsé d'Écho.
- Gestes configurables, recherche d'applis sur l'île, Deck (favoris, raccourcis, widgets), règles automatiques.
- Masquage automatique (plein écran, paysage, verrouillage, applis choisies).
- Fiabilité : service de maintien discret, surveillance, redémarrage au boot, tuile Réglages rapides, écran Fiabilité (commande adb copiable).
- Onboarding animé qui demande chaque autorisation, avec les étapes MagicOS et paramètres restreints ; écran Autorisations en direct.
- Mise à jour in-app depuis les releases GitHub, sauvegarde/restauration des réglages en JSON (manuelle et automatique), écran À propos.
