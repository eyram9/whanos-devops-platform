# 📦 Templates Kubernetes pour Whanos

Ce dossier contient les templates de base pour les déploiements Kubernetes.

## Fichiers

- `namespace.yaml` : Namespace Whanos
- `deployment-template.yaml` : Template Helm (pour référence, non utilisé actuellement)
- `ingress.yaml` : Template Ingress (pour référence)

## ⚠️ Note importante

**Les fichiers de déploiement Kubernetes sont générés automatiquement** par le script `link-project.groovy` lors du build Jenkins. Ces templates sont uniquement pour référence.

Le script génère :
- `deployment.yaml` : Déploiement de l'application
- `service.yaml` : Service NodePort pour exposer l'application

Ces fichiers sont créés dynamiquement à partir du fichier `whanos.yml` présent dans le dépôt Git du projet.

