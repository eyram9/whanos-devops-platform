# Installation de WHANOS

## Prérequis

- Ubuntu 20.04+ ou distribution Linux compatible
- Ansible 2.9+
- Accès SSH aux serveurs cibles
- Au moins 2 nœuds pour le cluster Kubernetes

## Variables d'environnement

Créez un fichier `ansible/vars.yml` avec les variables suivantes :

```yaml
# Jenkins
jenkins_host: "your-jenkins-server.com"
jenkins_user: "ubuntu"
jenkins_ssh_key: "/path/to/ssh/key"
jenkins_admin_password: "your-secure-password"

# Kubernetes
k8s_master_host: "your-k8s-master.com"
k8s_worker1_host: "your-k8s-worker1.com"
k8s_worker2_host: "your-k8s-worker2.com"
k8s_user: "ubuntu"
k8s_ssh_key: "/path/to/ssh/key"

# Docker Registry
registry_host: "your-registry-server.com"
registry_user: "ubuntu"
registry_ssh_key: "/path/to/ssh/key"
registry_username: "admin"
registry_password: "your-registry-password"
```

## Installation

1. **Cloner le dépôt :**
   ```bash
   git clone <repository-url>
   cd whanos
   ```

2. **Installer les dépendances Ansible :**
   ```bash
   cd ansible
   ansible-galaxy install -r requirements.yml
   ```

3. **Déployer l'infrastructure :**
   ```bash
   ansible-playbook -i inventory/hosts.yml playbooks/deploy.yml --extra-vars @vars.yml
   ```

4. **Vérifier le déploiement :**
   - Jenkins : http://your-jenkins-server.com:8080
   - Docker Registry : http://your-registry-server.com:5000
   - Kubernetes : `kubectl get nodes`

## Configuration post-installation

1. **Configurer les credentials Jenkins :**
   - Aller dans Jenkins > Manage Jenkins > Manage Credentials
   - Ajouter les credentials Git et Docker Registry

2. **Tester le déploiement :**
   - Créer un projet de test avec un dépôt Git
   - Utiliser le job "link-project" pour le lier à l'infrastructure

## Dépannage

### Problèmes courants

1. **Jenkins ne démarre pas :**
   ```bash
   sudo systemctl status jenkins
   sudo journalctl -u jenkins
   ```

2. **Kubernetes cluster non accessible :**
   ```bash
   kubectl cluster-info
   kubectl get nodes
   ```

3. **Docker Registry inaccessible :**
   ```bash
   curl http://your-registry-server.com:5000/v2/
   ```

### Logs utiles

- Jenkins : `/var/log/jenkins/jenkins.log`
- Kubernetes : `journalctl -u kubelet`
- Docker Registry : `journalctl -u docker-registry`
