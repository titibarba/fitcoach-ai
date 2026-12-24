# Politique de confidentialité — FitCoach AI

*Version 1.0 — à compléter avec le nom et les coordonnées de la personne responsable avant toute publication
(exigence de la Loi 25 au Québec et de Google Play).*

## Responsable de la protection des renseignements personnels

[Nom, adresse courriel de contact — à compléter]

## Données traitées et où elles sont conservées

Toutes les données restent **sur votre téléphone**, sauf ce que vous choisissez d'envoyer au coach IA (voir plus bas).
L'application ne contient ni publicité, ni outil d'analyse, ni compte en ligne. La sauvegarde automatique Android est
désactivée pour éviter une copie dans le nuage.

| Donnée | Utilisation | Protection |
|---|---|---|
| Profil (âge, taille, poids, sexe, objectifs, disponibilités, matériel) | Créer et adapter le programme | Base locale |
| Limitations et blessures (facultatif) | Exclure les exercices à risque | **Chiffré** (AES-GCM, clé dans l'Android Keystore) |
| Séances, séries, charges, effort perçu | Historique, progression | Base locale |
| Forme du jour, sommeil, fatigue (facultatif) | Adapter la séance | Base locale ; remarques et symptômes **chiffrés** |
| Fréquence cardiaque au repos et sommeil via Health Connect (facultatif, consentement séparé) | Indicateurs de récupération | Lecture seule ; aucune écriture dans Health Connect |
| Nutrition : réponses au questionnaire, hydratation, poids (module facultatif) | Repères généraux | Réponses **chiffrées** |
| Configuration du coach IA (adresse du serveur, jeton) | Connexion à votre serveur | Jeton **chiffré** |

## Coach IA (facultatif)

Désactivé par défaut. Lorsque vous l'activez :
- vos messages sont envoyés à **votre propre serveur intermédiaire**, puis à l'API d'Anthropic (Claude) pour produire
  la réponse ;
- l'assistant ne reçoit que les catégories que vous autorisez une par une (profil, limitations, programme, historique,
  récupération). Vos remarques libres de récupération ne lui sont jamais envoyées ;
- la conversation n'est pas enregistrée sur le téléphone. Le traitement par Anthropic est régi par les conditions
  et la politique de confidentialité d'Anthropic applicables à la clé d'API utilisée.

La dictée vocale utilise le service de reconnaissance vocale du téléphone, qui peut envoyer l'audio à son fournisseur
(par exemple Google). Vous pouvez toujours taper vos messages à la place.

## Vos droits

- **Accès et portabilité** : Profil → Réglages → « Exporter mes données » (fichier JSON lisible, données déchiffrées).
- **Retrait du consentement** : chaque partage (Health Connect, catégories du coach IA, nutrition) se désactive
  séparément ; les données concernées cessent d'être utilisées.
- **Effacement** : « Supprimer toutes mes données » efface la base, les réglages, la configuration du coach IA, détruit
  la clé de chiffrement et retire les autorisations Health Connect. Désinstaller l'application efface aussi tout.

## Santé

FitCoach AI ne pose aucun diagnostic. Les indicateurs (récupération, nutrition) sont des repères généraux ; en cas de
douleur, de symptôme inhabituel ou de condition médicale, consultez une ou un professionnel de la santé. En cas
d'urgence, composez le 911.
