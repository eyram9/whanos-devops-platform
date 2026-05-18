# 🚀 Whanos - Automated DevOps Infrastructure

> **Whanos** est une infrastructure DevOps automatisée qui permet de déployer automatiquement des applications dans un cluster Kubernetes simplement en poussant du code vers un dépôt Git. C'est l'équivalent d'un mini-Heroku ou d'un PaaS (Platform as a Service) que vous construisez vous-même.

[![License](https://img.shields.io/badge/license-MIT-blue.svg)](LICENSE)
[![Docker](https://img.shields.io/badge/docker-ready-blue.svg)](https://docker.com)
[![Kubernetes](https://img.shields.io/badge/kubernetes-compatible-green.svg)](https://kubernetes.io)
[![Jenkins](https://img.shields.io/badge/jenkins-automated-orange.svg)](https://jenkins.io)

## 📋 Table des matières

- [Vue d'ensemble](#-vue-densemble)
- [Architecture](#-architecture)
- [Langages supportés](#-langages-supportés)
- [Prérequis](#-prérequis)
- [Installation rapide](#-installation-rapide)
- [Configuration](#-configuration)
- [Utilisation](#-utilisation)
- [Exemples](#-exemples)
- [Documentation](#-documentation)
- [Contribution](#-contribution)

## 🎯 Vue d'ensemble

Whanos automatise complètement le cycle de vie de déploiement d'applications :

```
git push → Jenkins détecte → Build Docker → Push Registry → Deploy K8s → App accessible
```

### Fonctionnalités principales

- ✅ **Détection automatique** du langage (C, Java, JavaScript, Python, Befunge)
- ✅ **Build Docker** automatique (images standalone ou personnalisées)
- ✅ **Déploiement Kubernetes** avec configuration `whanos.yml`
- ✅ **Registry Docker** privé intégré
- ✅ **Interface Jenkins** pour la gestion des projets
- ✅ **Infrastructure as Code** avec Ansible

## 🏗️ Architecture

```
┌─────────────────┐    ┌─────────────────┐    ┌─────────────────┐
│   Développeur   │    │     Jenkins     │    │   Kubernetes    │
│                 │    │                 │    │                 │
│  git push  ────────→ │  Build & Test   │───→│   Deployment    │
│                 │    │                 │    │                 │
└─────────────────┘    └─────────────────┘    └─────────────────┘
                                │
                                ▼
                       ┌─────────────────┐
                       │ Docker Registry │
                       │                 │
                       │  Image Storage  │
                       └─────────────────┘
```

### Composants

- **Jenkins** : Serveur CI/CD qui orchestre les builds et déploiements
- **Docker Registry** : Stockage privé des images Docker
- **Kubernetes** : Orchestrateur pour l'exécution des applications
- **Ansible** : Automatisation du déploiement de l'infrastructure

## 🔧 Langages supportés

| Langage    | Détection           | Image de base              | Exemple                    |
|------------|---------------------|----------------------------|----------------------------|
| **C**      | `Makefile`          | `gcc:13.2`                 | Application avec Makefile  |
| **Java**   | `app/pom.xml`       | `maven:3-eclipse-temurin-21` | Spring Boot, Maven        |
| **JavaScript** | `package.json`  | `node:20.9`                | Express.js, React         |
| **Python** | `requirements.txt`  | `python:3.12`              | Flask, Django             |
| **Befunge** | `app/main.bf`      | `ubuntu:22.04`             | Langage ésotérique        |

### Types d'images Docker

#### Images Standalone
Pour les applications simples sans personnalisation :
```dockerfile
# Automatiquement générée si pas de Dockerfile
FROM whanos-python
COPY requirements.txt .
RUN pip install -r requirements.txt
COPY app/ app/
CMD ["python", "-m", "app"]
```

#### Images Base + Dockerfile personnalisé
Pour les applications nécessitant de la personnalisation :
```dockerfile
# Votre Dockerfile personnalisé
FROM whanos-python
COPY requirements.txt .
RUN pip install -r requirements.txt
COPY . .
RUN python setup.py install
CMD ["gunicorn", "app:app"]
```

## 📦 Prérequis

### Infrastructure minimale
- **3+ serveurs** (Jenkins, Registry, Kubernetes master + workers)
- **Ubuntu 20.04+** ou **Debian 11+**
- **4GB RAM** minimum par serveur
- **20GB stockage** minimum par serveur
- **Accès SSH** avec clés publiques

### Outils locaux
- **Ansible** 2.9+
- **Python** 3.8+
- **Git**

## ⚡ Installation rapide

### 1. Cloner le projet
```bash
git clone https://github.com/EpitechPGE3-2025/G-DOP-500-COT-5-1-whanos-3
cd whanos
```

### 2. Configurer l'inventaire
```bash
cp ansible/vars.yml.example ansible/vars.yml
# Éditer avec vos IPs et configurations
```

### 3. Déployer l'infrastructure
```bash
make deploy
# ou
./scripts/deploy.sh
```

### 4. Accéder à Jenkins
```bash
# Jenkins sera accessible sur : http://your-jenkins-ip:8080
# Credentials par défaut : admin / (voir vars.yml)
```

## ⚙️ Configuration

### ansible/vars.yml
```yaml
---
# Serveurs
jenkins_host: "192.168.1.10"
registry_host: "192.168.1.11"
k8s_master_host: "192.168.1.12"
k8s_worker_hosts:
  - "192.168.1.13"
  - "192.168.1.14"

# Configuration
docker_registry_port: 5000
jenkins_admin_password: "{{ vault_admin_password }}"

# Kubernetes
kube_network_plugin: calico
whanos_namespace: "whanos-apps"
```

### Secrets (Ansible Vault)
```bash
# Créer le fichier de secrets
ansible-vault create ansible/group_vars/vault.yml

# Contenu :
vault_admin_password: "votre-mot-de-passe-securise"
vault_registry_password: "mot-de-passe-registry"
```

## 🚀 Utilisation

### 1. Lier un projet à Whanos

Dans Jenkins, exécuter le job `link-project` :
- **Project name** : `mon-app`
- **Git URL** : `https://github.com/user/mon-app.git`
- **Credentials** : (optionnel pour repos privés)

### 2. Structure de projet

#### Application Python simple
```
mon-app/
├── requirements.txt          # Détection Python
├── app/
│   ├── __init__.py
│   └── main.py
└── whanos.yml               # Configuration déploiement (optionnel)
```

#### Application avec Dockerfile personnalisé
```
mon-app/
├── Dockerfile               # Dockerfile personnalisé
├── requirements.txt
├── app/
│   └── ...
└── whanos.yml
```

### 3. Configuration de déploiement (whanos.yml)

```yaml
deployment:
  replicas: 3
  resources:
    limits:
      memory: "512Mi"
      cpu: "500m"
    requests:
      memory: "256Mi"
      cpu: "250m"
  ports:
    - 5000
    - 8080
```

### 4. Déployer

```bash
git add .
git commit -m "Deploy to Whanos"
git push origin main
```

**Résultat** : L'application sera automatiquement buildée et déployée sur Kubernetes !

## 📖 Documentation

### Guides détaillés
- [Installation complète](docs/installation.md)
- [Configuration Ansible](docs/ansible-setup.md)
- [Gestion Jenkins](docs/jenkins-setup.md)
- [Déploiement Kubernetes](docs/kubernetes-setup.md)
- [Troubleshooting](docs/troubleshooting.md)

### Références techniques
- [Architecture détaillée](docs/architecture.md)
- [Images Docker](docs/docker-images.md)
- [Pipeline CI/CD](docs/pipeline.md)
- [API Kubernetes](docs/kubernetes-resources.md)

## 🔍 Vérification du déploiement

### Vérifier l'infrastructure
```bash
make check
```

### Vérifier manuellement
```bash
# Jenkins
curl -I http://jenkins-ip:8080

# Registry
curl http://registry-ip:5000/v2/_catalog

# Kubernetes
kubectl get nodes
kubectl get pods -n whanos-apps
```

## 🐛 Troubleshooting

### Problèmes courants

#### Jenkins ne peut pas build les images
```bash
# Vérifier Docker dans Jenkins
docker exec jenkins-container docker ps
```

#### Kubernetes ne peut pas pull les images
```bash
# Vérifier la connectivité au registry
kubectl run test --image=registry-ip:5000/test-image --dry-run=client
```

#### L'application n'est pas accessible
```bash
# Vérifier les services et ingress
kubectl get svc,ingress -n whanos-apps
```

### Logs utiles
```bash
# Logs Jenkins
docker logs jenkins-container

# Logs Kubernetes
kubectl logs -n whanos-apps deployment/mon-app

# Logs Registry
docker logs registry-container
```

## 🤝 Contribution

### Structure du projet
```
whanos/
├── ansible/                 # Infrastructure as Code
│   ├── roles/              # Rôles Ansible
│   ├── playbooks/          # Playbooks de déploiement
│   └── inventory/          # Configuration serveurs
├── images/                 # Images Docker par langage
│   ├── c/
│   ├── java/
│   ├── javascript/
│   ├── python/
│   └── befunge/
├── jenkins/                # Configuration Jenkins
├── kubernetes/             # Templates Kubernetes
├── scripts/                # Scripts utilitaires
└── docs/                   # Documentation
```

### Développement

1. **Fork** le projet
2. **Créer** une branche feature (`git checkout -b feature/amazing-feature`)
3. **Commit** les changements (`git commit -m 'Add amazing feature'`)
4. **Push** vers la branche (`git push origin feature/amazing-feature`)
5. **Ouvrir** une Pull Request

### Tests

```bash
# Tester les images Docker
./scripts/test-images.sh

# Tester l'infrastructure
cd ansible && ansible-playbook -i inventory/hosts.yml playbooks/test.yml

# Tester le pipeline complet
./scripts/test-pipeline.sh
```

## 📄 Licence

Ce projet est sous licence MIT. Voir le fichier [LICENSE](LICENSE) pour plus de détails.

## 👥 Équipe

- **Christian** ([@christian-github](https://github.com/eyram9)) - Images Docker & Conteneurisation
- **Pharel** ([@pharelouindou](https://github.com/pharelouindou)) - Jenkins & Automation CI/CD  
- **Malick** ([@rafickMalick](https://github.com/rafickMalick)) - Ansible & Infrastructure Kubernetes

## 🙏 Remerciements

- [Jenkins](https://jenkins.io/) pour l'automatisation CI/CD
- [Kubernetes](https://kubernetes.io/) pour l'orchestration
- [Docker](https://docker.com/) pour la conteneurisation
- [Ansible](https://ansible.com/) pour l'Infrastructure as Code
- [Kubespray](https://kubespray.io/) pour le déploiement Kubernetes

---

**Whanos** - *Déployez vos applications en un push Git* 🚀