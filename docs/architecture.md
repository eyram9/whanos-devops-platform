# Architecture WHANOS

## Vue d'ensemble

WHANOS est une infrastructure DevOps complète qui automatise le déploiement d'applications dans un cluster Kubernetes. L'architecture combine quatre technologies principales :

- **Docker** : Containerisation des applications
- **Jenkins** : Automatisation des builds et déploiements
- **Ansible** : Déploiement et configuration de l'infrastructure
- **Kubernetes** : Orchestration des conteneurs

## Composants principaux

### 1. Docker Registry
- **Rôle :** Stockage des images Docker
- **Technologie :** Docker Registry v2
- **Authentification :** htpasswd
- **Port :** 5000

### 2. Jenkins Master
- **Rôle :** Orchestrateur principal des builds
- **Configuration :** Configuration as Code (JCasC)
- **Jobs principaux :**
  - Build des images de base
  - Link-project (création de jobs dynamiques)
  - Jobs de déploiement par projet

### 3. Cluster Kubernetes
- **Rôle :** Orchestration des conteneurs
- **CNI :** Flannel
- **Namespace :** whanos
- **Minimum :** 2 nœuds (1 master + 1 worker)

## Flux de données

```mermaid
graph TD
    A[Push Git] --> B[Jenkins Webhook]
    B --> C[Détection Langage]
    C --> D[Build Image Docker]
    D --> E[Push Registry]
    E --> F[Parse whanos.yml]
    F --> G[Déploiement Kubernetes]
    G --> H[Exposition Service]
```

## Images Docker

### Images de base (Base Images)
- **whanos-c** : Environnement C avec GCC 13.2
- **whanos-java** : Environnement Java 21 avec Maven
- **whanos-javascript** : Environnement Node.js 20.9
- **whanos-python** : Environnement Python 3.12
- **whanos-befunge** : Environnement Befunge-93

### Images standalone
- Images complètes prêtes à l'emploi
- Incluent le code source et les dépendances
- Optimisées pour la production

## Configuration Jenkins

### Structure des jobs

```
Jenkins/
├── Whanos base images/
│   ├── whanos-c
│   ├── whanos-java
│   ├── whanos-javascript
│   ├── whanos-python
│   ├── whanos-befunge
│   └── Build all base images
├── Projects/
│   └── [Jobs dynamiques par projet]
└── link-project
```

### Pipeline de déploiement

1. **Checkout** : Récupération du code source
2. **Detect Language** : Analyse des fichiers de configuration
3. **Build Image** : Construction de l'image Docker
4. **Push Image** : Envoi vers le registry
5. **Deploy to Kubernetes** : Déploiement dans le cluster

## Sécurité

### Authentification
- **Jenkins :** Utilisateur admin avec mot de passe
- **Docker Registry :** htpasswd
- **Kubernetes :** RBAC activé

### Réseau
- **Jenkins :** Port 8080
- **Registry :** Port 5000
- **Kubernetes :** Ports dynamiques selon whanos.yml

## Monitoring et observabilité

### Logs
- **Jenkins :** `/var/log/jenkins/`
- **Kubernetes :** `kubectl logs`
- **Docker Registry :** `journalctl -u docker-registry`

### Métriques
- **Kubernetes :** Métriques de pods et services
- **Jenkins :** Métriques de builds
- **Docker :** Utilisation des ressources

## Haute disponibilité

### Redondance
- **Kubernetes :** Multi-nœuds avec réplication
- **Jenkins :** Sauvegarde de configuration
- **Registry :** Stockage persistant

### Récupération
- **Ansible :** Redéploiement idempotent
- **Kubernetes :** Auto-healing des pods
- **Jenkins :** Restauration depuis configuration

## Évolutivité

### Ajout de langages
1. Créer les Dockerfiles dans `images/nouveau-langage/`
2. Ajouter la détection dans le pipeline Jenkins
3. Mettre à jour la documentation

### Ajout de fonctionnalités
1. Modifier les templates Kubernetes
2. Étendre la configuration whanos.yml
3. Mettre à jour les playbooks Ansible

## Maintenance

### Mises à jour
- **Images de base :** Rebuild automatique quotidien
- **Jenkins :** Mise à jour via Ansible
- **Kubernetes :** Rolling updates

### Sauvegarde
- **Configuration Jenkins :** Export JCasC
- **Images Docker :** Registry backup
- **Kubernetes :** Etcd backup
