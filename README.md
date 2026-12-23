# BCMS — Banking Credit Management System

API REST sécurisée développée avec **Spring Boot 3.5** et **PostgreSQL 16** pour digitaliser le cycle de vie complet des prêts personnels d'un établissement bancaire : simulation de crédit, dépôt de demandes et pièces justificatives, instruction par les conseillers, approbation avec génération automatique d'échéancier, enregistrement des paiements, détection automatique des impayés et suivi des relances.

---

## Fonctionnalités principales

- **Authentification & RBAC (JWT)** : gestion des rôles `ROLE_CLIENT`, `ROLE_CHARGE` (chargé de clientèle) et `ROLE_ADMIN` avec Spring Security 6, hachage BCrypt et réponses d'erreurs normalisées (RFC 7807 `ProblemDetail`).
- **Gestion des profils & comptes** : consultation/mise à jour des profils clients et conseillers, administration des comptes utilisateurs.
- **Simulation de crédit** : calcul stateless des échéances selon la méthode du **capital constant** avec validation métier des bornes par type de prêt.
- **Demandes de crédit & pièces justificatives** : soumission et suivi des demandes, filtrage par portefeuille conseiller, upload/download sécurisé de documents (`PDF`, `JPG`, `PNG`) stockés en `BYTEA` dans PostgreSQL.
- **Approbation & génération d'échéancier** : validation ou refus motivé d'une demande, création automatique du contrat de crédit et génération de l'échéancier complet.
- **Enregistrement des paiements** : paiement d'échéances avec verrou pessimiste (`PESSIMISTIC_WRITE`), garde d'idempotence et historique paginé côté client.
- **Détection des impayés & relances** : tâche planifiée quotidienne (cron) de détection des échéances en retard avec déclenchement manuel, liste de travail conseiller sans requêtes N+1 et journalisation des relances.

---

## Stack technique

| Couche | Technologie | Version |
|---|---|---|
| Langage | Java | 21 LTS |
| Framework backend | Spring Boot | 3.5.0 |
| Sécurité | Spring Security + JJWT | 6.5.x / 0.12.6 |
| Persistance | Spring Data JPA / Hibernate | 6.6.x |
| Base de données | PostgreSQL | 16 |
| Migrations BDD | Flyway | 10.x |
| Pool de connexions | HikariCP | 5.x |
| Documentation API | springdoc-openapi (Swagger UI) | 2.6.0 |
| Mapping DTO | MapStruct | 1.6.3 |
| Productivité | Lombok | 1.18.34 |
| Tests | JUnit 5, Mockito, Spring Security Test | 21 suites de tests |

---

## Prérequis

- **Java 21**
- **Maven 3.9+**
- **PostgreSQL 16** (ou Docker / Docker Compose)
- Variable d'environnement `JWT_SECRET` (clé Base64 d'au moins 256 bits)

---

## Installation et lancement

### 1. Démarrer PostgreSQL

Avec Docker Compose (recommandé) :

```bash
docker compose up -d
```

PostgreSQL 16 démarre sur le port `5432` avec la base `bcms_db`, l'utilisateur `bcms_user` et le mot de passe `bcms_password`.

### 2. Configurer le profil de développement

Copier le modèle de configuration :

```bash
cp src/main/resources/application-dev.yml.example src/main/resources/application-dev.yml
```

Variables d'environnement supportées :

| Variable | Description | Valeur par défaut (dev) |
|---|---|---|
| `DB_URL` | URL JDBC PostgreSQL | `jdbc:postgresql://localhost:5432/bcms_db` |
| `DB_USER` | Utilisateur PostgreSQL | `bcms_user` |
| `DB_PASSWORD` | Mot de passe PostgreSQL | `bcms_password` |
| `JWT_SECRET` | Clé secrète JWT (obligatoire, ≥ 256 bits) | *(aucune)* |

### 3. Définir `JWT_SECRET`

```bash
export JWT_SECRET="votre_cle_secrete_base64_minimum_32_caracteres"
```

### 4. Lancer l'application

```bash
mvn spring-boot:run
```

Flyway applique automatiquement les migrations (`V1` à `V5`) au démarrage et `DataInitializer` injecte des données de démonstration (1 admin, 2 conseillers, 3 clients, 3 types de prêt : Prêt Personnel, Prêt Immobilier, Prêt Auto).

### 5. Documentation interactive (Swagger UI)

Une fois l'application démarrée :

```
http://localhost:8080/swagger-ui.html
```

---

## Lancer les tests

```bash
mvn test
```

---

## Architecture du projet

```text
src/
├── main/
│   ├── java/com/bcms/
│   │   ├── admin/          # Gestion administrative des comptes
│   │   ├── advisor/        # Endpoints portefeuille conseiller
│   │   ├── approval/       # Approbation / refus des demandes de crédit
│   │   ├── auth/           # Authentification JWT (login, register)
│   │   ├── client/         # Profil client et DTOs
│   │   ├── config/         # DataInitializer, PasswordConfig
│   │   ├── credit/         # Demandes de crédit et cycle de vie
│   │   ├── document/       # Upload / download des justificatifs (BYTEA)
│   │   ├── entity/         # Modèle JPA (héritage JOINED, NUMERIC(15,2), OffsetDateTime)
│   │   ├── exception/      # GlobalExceptionHandler (RFC 7807 ProblemDetail)
│   │   ├── loantype/       # Catalogue des types de prêt
│   │   ├── payment/        # Paiements, détection impayés (cron) et relances
│   │   ├── repayment/      # Crédits actifs et génération d'échéanciers
│   │   ├── repository/     # Repositories partagés
│   │   ├── security/       # JwtTokenProvider, JwtAuthenticationFilter, SecurityConfig
│   │   ├── simulation/     # Simulateur de prêt (capital constant)
│   │   └── BcmsApplication.java
│   └── resources/
│       ├── db/migration/   # Migrations Flyway (V1 à V5)
│       ├── application.yml
│       ├── application-dev.yml.example
│       └── application-prod.yml
└── test/
    └── java/com/bcms/      # Tests unitaires et tranches WebMvc / Security (21 classes)
```

---

## Choix techniques notables

- **OSIV désactivé (`open-in-view: false`)** dans tous les profils afin d'éviter les requêtes implicites hors transaction.
- **Schéma strictement géré par Flyway (`ddl-auto: validate`)** pour garantir des migrations reproductibles.
- **Précision financière** : montants stockés en `BigDecimal` / `NUMERIC(15,2)` et horodatages en `TIMESTAMP WITH TIME ZONE` (`OffsetDateTime`).
- **Stockage autonome des documents** : métadonnées (`Document`) séparées du contenu binaire (`DocumentContent` en `BYTEA` chargé en `LAZY`), sans dépendance au système de fichiers.
- **Sécurité anti-énumération** : contrôle strict d'appartenance au portefeuille conseiller sur les demandes, crédits, paiements et relances.
