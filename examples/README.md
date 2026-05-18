# Exemples de fichiers whanos.yml

Ce dossier contient des exemples de fichiers `whanos.yml` pour différents cas d'usage.

## 🚀 Utilisation

1. **Copie** l'exemple qui correspond à ton besoin
2. **Renomme** le fichier en `whanos.yml`
3. **Place** le fichier à la racine de ton dépôt Git
4. **Push** vers ton dépôt
5. **Lance** le build dans Jenkins

## 📋 Exemples disponibles

### whanos-simple.yml
**Minimum requis** pour déployer sur Kubernetes
- 1 réplique
- Pas de ressources définies
- Pas de ports

### whanos.yml (exemple de base)
**Configuration standard**
- 1 réplique
- Ressources définies
- 1 port (8080)

### whanos-complet.yml
**Configuration complète**
- 3 répliques
- Ressources complètes
- Ports multiples

### Par langage
- `whanos-python.yml` - Pour Python/Flask
- `whanos-nodejs.yml` - Pour Node.js/Express
- `whanos-java.yml` - Pour Java/Spring Boot
- `whanos-c.yml` - Pour applications C

## 📝 Structure du fichier

```yaml
deployment:
  replicas: 1              # Nombre d'instances (défaut: 1)
  
  resources:               # Optionnel
    requests:
      memory: "64Mi"
      cpu: "100m"
    limits:
      memory: "128Mi"
      cpu: "200m"
  
  ports:                   # Optionnel - si défini, crée un Service
    - 8080
```

## ✅ Ce qui se passe après le push

1. Jenkins détecte le changement (polling SCM)
2. Build l'image Docker
3. Push vers le registry
4. Si `whanos.yml` existe avec `deployment:` :
   - Crée le namespace `whanos` (si n'existe pas)
   - Crée un Deployment Kubernetes
   - Crée un Service NodePort (si ports définis)
5. L'application est déployée !

## 🔍 Vérifier le déploiement

```bash
# Vérifier les déploiements
kubectl get deployments -n whanos

# Vérifier les pods
kubectl get pods -n whanos

# Vérifier les services
kubectl get services -n whanos

# Voir les logs
kubectl logs -n whanos -l app=<nom-de-ton-app>
```

