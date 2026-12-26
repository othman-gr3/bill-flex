# Jalon 7 — Notifications de facture avec Kafka

## Correspondance avec le TP

Le rôle de commandes-service revient à service-facturation. La création d'une facture produit un brouillon. Seule son émission par `PATCH /service-facturation/invoices/{id}/emettre` déclenche le courriel. Les lectures OpenFeign et les contrôles V6 restent synchrones.

Le topic `notification.email.requested` contient trois partitions, une réplique et sept jours de rétention. Le broker KRaft 3.9.0 refuse la création automatique. Le service ponctuel kafka-init crée le topic explicitement et contrôle sa configuration. Sa sortie avec le code 0 est normale.

Chaque service possède son propre record Java. La clé Kafka est le numéro de facture en chaîne. Le JSON V1 contient `eventId` (UUID), `eventVersion` (1), `occurredAt` (UTC), `correlationId` (clé d'idempotence de création ou invoice- suivi du numéro pour les données initiales), `commandeId` (numéro de facture), `email`, `sujet` et `contenu`.

## Démonstration avec Docker Desktop

Depuis la racine BillFlex-V7, en mode conteneurs Linux, libérer les ports 8000, 8090, 9092, 1025 et 8025. Si la pile V6 occupe ces ports, la mettre en pause en arrêtant ses conteneurs sans supprimer ses volumes. Prévoir un accès réseau pour les images et les dépendances Maven.

```powershell
.\validate-v7.ps1
```

Le script lance Mailpit, Kafka et Kafka UI, décrit le topic, construit la pile puis attend les routes de la Gateway. Il crée une facture pour le client et l'abonnement 3 sur une période libre, l'émet, compare les identifiants des journaux et recherche un nouveau courriel dans Mailpit. Il laisse les services en marche pour les captures. Le proxy Docker utilise le port 8000. Le Config Server lit le dossier config-repo local monté en lecture seule.

## Variante manuelle

```powershell
docker compose up -d mailpit kafka-ui
docker compose logs kafka-init
docker compose exec kafka /opt/kafka/bin/kafka-topics.sh --bootstrap-server kafka:29092 --describe --topic notification.email.requested
docker compose up -d --build
docker compose ps
```

Vérifier le topic avant de lancer les applications. Importer [la collection V7](postman/BillFlex-v7.0.postman_collection.json) dans Postman. Exécuter les trois requêtes dans l'ordre. Choisir une période libre à chaque essai. Les réponses attendues sont 201, 200 puis 409. Vérifier dans Kafka UI que la seconde tentative d'émission ne produit aucun nouveau message.

Pour lancer les applications dans IntelliJ, utiliser uniquement la première commande Docker, vérifier kafka-init, puis démarrer Config Server, Eureka, Gateway, clients, abonnements, facturation et notification. Utiliser le profil native avec `SPRING_CLOUD_CONFIG_SERVER_NATIVE_SEARCH_LOCATIONS` pointant vers le dossier config-repo sous forme d'URI file absolue pour tester la configuration locale. Régler baseUrl sur http://localhost:8080 dans Postman. Les applications locales utilisent localhost:9092 et celles de Compose kafka:29092.

## Captures de la démonstration

[Voir les cinq captures dans le README](../README.md#validation-du-jalon-7)

| Capture | Vérification |
|---|---|
| [01-topic.png](screenshots/v7/01-topic.png) | [Kafka UI](http://localhost:8090) → local-kraft → Topics → notification.email.requested. Montrer les partitions 0, 1, 2 et la réplication 1. |
| [02-message.png](screenshots/v7/02-message.png) | Messages → afficher depuis le début, ouvrir le JSON de la facture et montrer la clé, eventId, correlationId, commandeId, partition et offset. |
| [03-publication.png](screenshots/v7/03-publication.png) | Afficher le journal de service-facturation après confirmation du broker. |
| [04-reception.png](screenshots/v7/04-reception.png) | Afficher les lignes de réception et d'envoi SMTP de notification-service pour le même eventId. |
| [05-mailpit.png](screenshots/v7/05-mailpit.png) | [Mailpit](http://localhost:8025) → ouvrir la facture pour finance@maghreb-log.ma. Montrer numéro, période et montant TTC. |

```powershell
docker compose logs --no-color service-facturation | Select-String -SimpleMatch '[Kafka]'
docker compose logs --no-color notification-service | Select-String -SimpleMatch '[Kafka]'
```

Les deux journaux doivent présenter le même eventId, la même partition et le même offset que Kafka UI. Une réponse 200 seule démontre l'émission de facture, pas la livraison de l'e-mail. Conserver la pile V6 et ses volumes jusqu'à validation des cinq captures. La copie V7 est isolée et ne démarre aucun service RabbitMQ.

## Garanties et limites

L'ordre est garanti dans une partition. Le groupe notification-service-group lit depuis le début si aucun offset n'existe. Le consommateur ignore le type Java distant, valide le DTO, envoie le message SMTP puis laisse Spring Kafka valider l'offset en mode record. Une interruption entre envoi et validation peut produire un doublon. L'idempotence du producteur et acks=all ne rendent pas atomiques le commit H2 et la publication. Une panne après le commit peut perdre l'événement. Le TP réserve l'Outbox à V8.

Exécuter `mvn test` avec Java 17 pour les tests du projet. Après les captures, `docker compose down` arrête la pile V7 sans effacer le volume Kafka. Les bases H2 en mémoire sont réinitialisées lors du redémarrage.
