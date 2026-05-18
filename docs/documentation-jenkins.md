# 🔧 Documentation Technique - Jenkins CI/CD Whanos

## Vue d'ensemble

Jenkins est le cœur du système CI/CD Whanos. Il orchestre automatiquement le build des images Docker, leur push vers le registry, et le déploiement sur Kubernetes. Tous les processus sont automatisés via des jobs configurables et des scripts de pipeline.

## Architecture Jenkins

### Composants principaux

```
┌─────────────────────────────────────────────┐
│           Jenkins Master                     │
├─────────────────────────────────────────────┤
│                                             │
│  ┌─────────────────────────────────────┐   │
│  │  Configuration as Code (JCasC)       │   │
│  │  - jenkins.yaml                     │   │
│  │  - Plugins                          │   │
│  │  - Credentials                      │   │
│  └─────────────────────────────────────┘   │
│                                             │
│  ┌─────────────────────────────────────┐   │
│  │  Jobs Whanos                        │   │
│  │  ├── Build base images              │   │
│  │  ├── link-project                   │   │
│  │  └── Projects/*                     │   │
│  └─────────────────────────────────────┘   │
│                                             │
│  ┌─────────────────────────────────────┐   │
│  │  Scripts                             │   │
│  │  ├── build-and-deploy.sh            │   │
│  │  └── deploy-to-k8s.py               │   │
│  └─────────────────────────────────────┘   │
│                                             │
│  ┌─────────────────────────────────────┐   │
│  │  Docker Integration                  │   │
│  │  - Docker socket monté               │   │
│  │  - Accès aux images                  │   │
│  └─────────────────────────────────────┘   │
│                                             │
└─────────────────────────────────────────────┘
         │              │              │
         ▼              ▼              ▼
    [Docker]      [Registry]     [Kubernetes]
```

### Installation et configuration

**Méthode de déploiement** :
- **Docker Compose** (local) : `docker-compose-whanos.yml`
- **Ansible** (production) : Role `jenkins`

**Image utilisée** : `jenkins/jenkins:lts`

**Ports** :
- **8080** : Interface web (8081 en local)
- **50000** : Agent communication

**Volumes** :
```yaml
volumes:
  - jenkins_home:/var/jenkins_home
  - /var/run/docker.sock:/var/run/docker.sock
```

**Configuration Docker** :
- Socket Docker monté pour permettre les builds
- User : `root` (pour accès Docker complet)
- Permissions : Accès complet au daemon Docker

## Configuration as Code (JCasC)

### Fichier de configuration

**Localisation** : `jenkins/jenkins.yaml`

**Structure** :
```yaml
jenkins:
  systemMessage: "Whanos - Automated Deployment Infrastructure"
  numExecutors: 4
  mode: NORMAL
  
  securityRealm:
    local:
      allowsSignup: false
      users:
        - id: admin
          password: ${ADMIN_PASSWORD}
          
  authorizationStrategy:
    globalMatrix:
      permissions:
        - "Overall/Administer:admin"
        - "Overall/Read:authenticated"

unclassified:
  location:
    url: ${JENKINS_URL}
    
credentials:
  system:
    domainCredentials:
      - credentials:
          - usernamePassword:
              id: "docker-registry"
              username: ${REGISTRY_USER}
              password: ${REGISTRY_PASSWORD}
```

### Variables d'environnement

Les variables sont injectées via :
- **Ansible** : Templates Jinja2
- **Docker Compose** : Variables d'environnement
- **Secrets** : Ansible Vault pour les mots de passe

### Plugins requis

**Liste dans** : `jenkins/plugins.txt`

**Plugins essentiels** :
```
git:latest
workflow-aggregator:latest
docker-workflow:latest
kubernetes:latest
job-dsl:latest
configuration-as-code:latest
```

**Installation automatique** :
- Via Ansible lors du déploiement
- Via plugin manager au premier démarrage

## Structure des Jobs

### Hiérarchie des dossiers

```
Jenkins/
├── Whanos base images/
│   ├── whanos-c
│   ├── whanos-java
│   ├── whanos-javascript
│   ├── whanos-python
│   ├── whanos-befunge
│   └── Build all base images
│
├── Projects/
│   ├── projet-1/          # Jobs créés dynamiquement
│   ├── projet-2/
│   └── ...
│
└── link-project            # Job pour créer des projets
```

### 1. Jobs "Whanos base images"

**Objectif** : Construire les images de base pour chaque langage

**Exemple : Job "whanos-python"**

**Type** : Freestyle project

**Configuration** :
```groovy
description('Build whanos-python base image')

steps {
    shell('''
        cd /var/jenkins_home
        docker build -t whanos-python \
            -f images/python/Dockerfile.base \
            images/python/
        docker tag whanos-python \
            ${DOCKER_REGISTRY_URL}/whanos-python:latest
        docker push ${DOCKER_REGISTRY_URL}/whanos-python:latest
    ''')
}

triggers {
    // Build manuel uniquement
}
```

**Job "Build all base images"** :
- **Type** : Pipeline ou Multi-configuration
- **Action** : Déclenche tous les jobs individuels
- **Utilisation** : Après déploiement initial

### 2. Job "link-project"

**Objectif** : Créer dynamiquement un nouveau job pour un projet Git

**Type** : Freestyle project avec paramètres

**Paramètres** :
- **PROJECT_NAME** (String) : Nom du projet
- **GIT_URL** (String) : URL du dépôt Git
- **GIT_CREDENTIALS** (Credentials, optionnel) : Pour repos privés

**Script principal** : `scripts/link-project.groovy`

**Fonctionnement** :
1. Récupère les paramètres
2. Utilise Job DSL pour créer le job
3. Configure le SCM (Git)
4. Configure les triggers (polling)
5. Ajoute le script de build

**Job DSL généré** :
```groovy
job('Projects/' + PROJECT_NAME) {
    description('Auto-generated job for ' + PROJECT_NAME)
    
    scm {
        git {
            remote {
                url(GIT_URL)
                credentials(GIT_CREDENTIALS)
            }
            branch('*/main')
        }
    }
    
    triggers {
        scm('* * * * *')  // Polling chaque minute
    }
    
    steps {
        shell('/var/jenkins_home/scripts/build-and-deploy.sh')
    }
}
```

### 3. Jobs de projets (dynamiques)

**Création** : Automatique via `link-project`

**Configuration automatique** :
- **SCM** : Git avec URL fournie
- **Triggers** : Polling SCM chaque minute
- **Build step** : Script `build-and-deploy.sh`
- **Workspace** : Dossier du projet dans Jenkins

**Cycle de vie** :
```
Git Push → Polling détecte → Checkout → Build → Deploy
```

## Script de build et déploiement

### Script principal : `build-and-deploy.sh`

**Localisation** : `/var/jenkins_home/scripts/build-and-deploy.sh`

**Fonctionnalités** :

#### 1. Détection automatique du langage

```bash
detect_language() {
    if [ -f "Makefile" ]; then
        echo "c"
    elif [ -f "app/pom.xml" ]; then
        echo "java"
    elif [ -f "package.json" ]; then
        echo "javascript"
    elif [ -f "requirements.txt" ]; then
        echo "python"
    elif [ -f "app/main.bf" ]; then
        echo "befunge"
    else
        echo "unknown"
    fi
}
```

**Logique** : Analyse les fichiers présents dans le workspace

#### 2. Build Docker intelligent

**Avec Dockerfile personnalisé** :
```bash
if [ -f "Dockerfile" ]; then
    echo "Custom Dockerfile found, using base image approach"
    docker build -t "${REGISTRY}/${IMAGE_TAG}" .
fi
```

**Sans Dockerfile (standalone)** :
```bash
else
    echo "No Dockerfile found, using standalone image"
    DOCKERFILE_PATH="${JENKINS_HOME}/images/${LANGUAGE}/Dockerfile.standalone"
    docker build -t "${REGISTRY}/${IMAGE_TAG}" \
        -f "${DOCKERFILE_PATH}" .
fi
```

#### 3. Push vers registry

```bash
# Push avec tag de build
docker push "${REGISTRY}/${IMAGE_TAG}"

# Tag latest et push
docker tag "${REGISTRY}/${IMAGE_TAG}" \
    "${REGISTRY}/${PROJECT_NAME}:latest"
docker push "${REGISTRY}/${PROJECT_NAME}:latest"
```

**Stratégie de tags** :
- `{project}:{BUILD_NUMBER}` : Tag unique par build
- `{project}:latest` : Tag toujours à jour

#### 4. Déploiement Kubernetes conditionnel

```bash
if [ -f "whanos.yml" ]; then
    echo "whanos.yml found, deploying to Kubernetes..."
    python3 "${JENKINS_HOME}/scripts/deploy-to-k8s.py" \
        --project "${PROJECT_NAME}" \
        --image "${REGISTRY}/${PROJECT_NAME}:latest" \
        --config whanos.yml \
        --namespace "${WHANOS_NAMESPACE}"
else
    echo "No whanos.yml found, skipping Kubernetes deployment"
fi
```

**Conditions** :
- Fichier `whanos.yml` présent → Déploiement
- Fichier absent → Build seulement

### Variables d'environnement Jenkins

**Automatiquement disponibles** :
- `JOB_NAME` : Nom du job (ex: `Projects/mon-app`)
- `BUILD_NUMBER` : Numéro du build
- `WORKSPACE` : Chemin du workspace
- `JENKINS_HOME` : `/var/jenkins_home`

**Configurées** :
- `DOCKER_REGISTRY_URL` : URL du registry (ex: `localhost:5000`)
- `WHANOS_NAMESPACE` : Namespace Kubernetes (ex: `whanos-apps`)

## Intégration Docker

### Configuration Docker dans Jenkins

**Méthode** : Montage du socket Docker

**docker-compose.yml** :
```yaml
jenkins:
  volumes:
    - /var/run/docker.sock:/var/run/docker.sock
  user: root
```

**Vérification** :
```bash
# Depuis Jenkins
docker ps
docker images
docker build ...
```

**Avantages** :
- Accès direct au daemon Docker
- Pas besoin d'agent Docker séparé
- Builds rapides

**Inconvénients** :
- Sécurité : Accès root au Docker
- Solution : Limiter les permissions en production

### Build d'images depuis Jenkins

**Commande typique** :
```bash
docker build -t ${REGISTRY}/${IMAGE_NAME} \
    -f ${DOCKERFILE_PATH} \
    ${WORKSPACE}
```

**Contexte de build** :
- `WORKSPACE` : Contient le code cloné depuis Git
- Dockerfile : Soit dans workspace, soit dans images/

## Intégration Git/SCM

### Configuration SCM

**Type** : Git

**Configuration automatique** :
```groovy
scm {
    git {
        remote {
            url('https://github.com/user/project.git')
            credentials('git-credentials')  // Optionnel
        }
        branch('*/main')
    }
}
```

### Polling automatique

**Configuration** :
```groovy
triggers {
    scm {
        scmpoll_spec('* * * * *')  // Chaque minute
    }
}
```

**Fonctionnement** :
1. Jenkins vérifie le dépôt Git chaque minute
2. Compare les commits avec le dernier build
3. Si changement détecté → Déclenche le build automatiquement

**Alternatives** :
- **Webhooks** : Plus efficace, nécessite configuration Git
- **Polling manuel** : Moins réactif mais plus simple

### Support repos privés

**Credentials** :
- Type : Username/Password ou SSH
- Stockage : Jenkins credentials store
- Utilisation : Via ID dans la configuration SCM

## Script Python de déploiement Kubernetes

### Script : `deploy-to-k8s.py`

**Localisation** : `/var/jenkins_home/scripts/deploy-to-k8s.py`

**Fonctionnalités** :

#### 1. Parsing de whanos.yml

```python
def load_whanos_config(whanos_file):
    with open(whanos_file, 'r') as f:
        config = yaml.safe_load(f)
    return config.get('deployment', {})
```

**Structure attendue** :
```yaml
deployment:
  replicas: 3
  ports:
    - 5000
    - 8080
  resources:
    requests:
      memory: "128Mi"
      cpu: "100m"
    limits:
      memory: "256Mi"
      cpu: "200m"
```

#### 2. Génération des manifests Kubernetes

**Deployment** :
```python
deployment = {
    'apiVersion': 'apps/v1',
    'kind': 'Deployment',
    'metadata': {
        'name': project_name,
        'namespace': 'whanos',
    },
    'spec': {
        'replicas': replicas,
        'template': {
            'spec': {
                'containers': [{
                    'name': project_name,
                    'image': image_name,
                    'ports': [...],
                    'resources': {...}
                }]
            }
        }
    }
}
```

**Service** :
```python
service = {
    'apiVersion': 'v1',
    'kind': 'Service',
    'spec': {
        'type': 'LoadBalancer',
        'ports': [...],
        'selector': {'app': project_name}
    }
}
```

#### 3. Application avec kubectl

```python
# Écriture du manifest temporaire
manifest_file = f'/tmp/{name}.yaml'
with open(manifest_file, 'w') as f:
    yaml.dump(manifest, f)

# Application
subprocess.run(['kubectl', 'apply', '-f', manifest_file])
```

#### 4. Attente du déploiement

```python
subprocess.run([
    'kubectl', 'rollout', 'status',
    f'deployment/{project_name}',
    '-n', 'whanos',
    '--timeout=300s'
])
```

## Pipeline complet

### Flux end-to-end

```
┌─────────────┐
│  Git Push   │
└──────┬──────┘
       │
       ▼
┌─────────────────┐
│  Jenkins Polling│  (Chaque minute)
│  Détection      │
└──────┬──────────┘
       │
       ▼
┌─────────────────┐
│  Checkout Git   │  (Clone du code)
└──────┬──────────┘
       │
       ▼
┌─────────────────┐
│  Detect Language│  (Analyse fichiers)
└──────┬──────────┘
       │
       ▼
┌─────────────────┐
│  Build Docker   │  (Image standalone ou custom)
└──────┬──────────┘
       │
       ▼
┌─────────────────┐
│  Push Registry  │  (localhost:5000)
└──────┬──────────┘
       │
       ▼
┌─────────────────┐
│  Parse whanos.yml│ (Si présent)
└──────┬──────────┘
       │
       ▼
┌─────────────────┐
│  Deploy K8s     │  (Deployment + Service)
└──────┬──────────┘
       │
       ▼
┌─────────────────┐
│  Wait & Verify  │  (Rollout status)
└─────────────────┘
```

### Durée typique

- **Checkout** : 5-10 secondes
- **Build Docker** : 30 secondes - 5 minutes (selon langage)
- **Push Registry** : 10-30 secondes
- **Deploy K8s** : 30 secondes - 2 minutes
- **Total** : 1-8 minutes selon complexité

## Monitoring et logs

### Logs des builds

**Accès** :
- Interface Jenkins : Console Output du build
- Fichiers : `/var/jenkins_home/jobs/{job}/builds/{number}/log`

**Contenu** :
- Sortie de chaque commande
- Erreurs de build
- Statut de chaque étape

### Métriques

**Disponibles via Jenkins** :
- Durée des builds
- Taux de succès/échec
- Tendances historiques

**Export** : Possible via API Jenkins

## Sécurité

### Authentification

**Configuration** :
- User admin obligatoire
- Pas d'inscription libre (`allowsSignup: false`)
- Mots de passe via Ansible Vault

### Autorisation

**Stratégie** : Matrix-based
- Admin : Accès complet
- Authenticated : Lecture seule

### Credentials

**Stockage** : Jenkins credentials store (chiffré)
- Git credentials
- Registry credentials
- Kubernetes kubeconfig

## Troubleshooting

### Build échoue

**Problèmes courants** :

1. **Docker non accessible** :
   ```bash
   # Vérifier le socket
   docker exec jenkins docker ps
   ```

2. **Registry inaccessible** :
   ```bash
   # Tester depuis Jenkins
   docker exec jenkins curl http://registry:5000/v2/
   ```

3. **Langage non détecté** :
   - Vérifier les fichiers de détection
   - Vérifier la structure du projet

4. **Kubernetes déploiement échoue** :
   - Vérifier `kubectl` configuré
   - Vérifier le namespace existe
   - Vérifier les permissions RBAC

### Performance

**Optimisations** :
- Utiliser le cache Docker
- Polling moins fréquent si nécessaire
- Nettoyage des anciens builds

**Nettoyage** :
```groovy
post {
    always {
        cleanWs()  // Nettoyer le workspace
    }
}
```

## Maintenance

### Mise à jour Jenkins

**Méthode** :
- Via Ansible (recommandé)
- Via Docker : Rebuild avec nouvelle image

**Backup** :
```bash
# Backup configuration
tar -czf jenkins-backup.tar.gz /var/jenkins_home
```

### Ajout de fonctionnalités

**Nouveau langage** :
1. Ajouter détection dans `build-and-deploy.sh`
2. Créer job de build d'image base
3. Mettre à jour documentation

**Nouvelle étape de pipeline** :
1. Modifier `build-and-deploy.sh`
2. Tester avec projet de test
3. Déployer sur Jenkins

---

**Dernière mise à jour** : Novembre 2025  
**Version** : 1.0



