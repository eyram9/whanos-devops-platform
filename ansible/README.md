# 🔧 Ansible pour Whanos

Ce dossier contient les playbooks et rôles Ansible pour déployer l'infrastructure Whanos.

## 📁 Structure

```
ansible/
├── inventory/          # Inventaire des serveurs
│   └── hosts.yml       # Définition des hosts (à configurer)
├── group_vars/         # Variables par groupe
│   ├── all.yml         # Variables globales
│   └── vars.yml.example # Exemple de variables (à copier)
├── playbooks/          # Playbooks principaux
│   └── deploy.yml      # Playbook de déploiement
├── roles/              # Rôles Ansible (à créer)
└── requirements.yml    # Dépendances Ansible Galaxy
```

## 🚀 Utilisation

### 1. Installer les dépendances

```bash
cd ansible
ansible-galaxy install -r requirements.yml
```

### 2. Configurer l'inventaire

Édite `inventory/hosts.yml` et remplace les IPs par celles de tes serveurs :

```yaml
jenkins-server:
  ansible_host: 192.168.1.10  # Ton IP Jenkins
  ansible_user: ubuntu
```

### 3. Configurer les variables (optionnel)

```bash
# Copie l'exemple
cp group_vars/vars.yml.example group_vars/vars.yml

# Édite avec tes valeurs
nano group_vars/vars.yml

# Ou chiffre avec Ansible Vault pour les secrets
ansible-vault create group_vars/vault.yml
```

### 4. Déployer l'infrastructure

```bash
# Test de connexion
ansible all -i inventory/hosts.yml -m ping

# Déployer
ansible-playbook -i inventory/hosts.yml playbooks/deploy.yml
```

## ⚠️ Note importante

**Ce playbook est un template de base.** Pour un déploiement complet :

1. **Kubernetes** : Utilise Kubespray, kubeadm, ou k3s selon tes besoins
2. **Jenkins** : Utilise `docker-compose-whanos.yml` pour un déploiement local rapide
3. **Docker Registry** : Déployé via Docker Compose dans ce projet

## 📝 Variables principales

Voir `group_vars/all.yml` pour toutes les variables configurables :
- `jenkins_port` : Port Jenkins (défaut: 8080)
- `registry_port` : Port Registry (défaut: 5000)
- `whanos_namespace` : Namespace Kubernetes (défaut: whanos)
- `kube_version` : Version Kubernetes

## 🔒 Sécurité

- Ne commite **jamais** `group_vars/vars.yml` ou `group_vars/vault.yml`
- Utilise Ansible Vault pour les secrets :
  ```bash
  ansible-vault encrypt group_vars/vault.yml
  ```

