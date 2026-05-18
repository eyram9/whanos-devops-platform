# 📦 Accès au Docker Registry Whanos

## 🔗 URL du Registry

**URL du Registry :** `http://localhost:5000`

**Depuis une autre machine :** `http://<IP_DE_LA_MACHINE>:5000`

## 🌐 Accès Web

### Interface Web du Registry

Le Docker Registry n'a pas d'interface web par défaut. Pour voir les images :

```bash
# Lister toutes les images
curl http://localhost:5000/v2/_catalog

# Lister les tags d'une image spécifique
curl http://localhost:5000/v2/<nom-image>/tags/list

# Exemple :
curl http://localhost:5000/v2/test3/tags/list
```

### Utiliser un outil de visualisation (optionnel)

Pour une interface web, tu peux utiliser `registry-ui` :

```bash
docker run -d -p 8081:80 \
  -e REGISTRY_URL=http://localhost:5000 \
  joxit/docker-registry-ui:latest
```

Puis accède à : `http://localhost:8081`

## 📋 Commandes Utiles

### Lister les images

```bash
# Toutes les images
curl -s http://localhost:5000/v2/_catalog | jq

# Si jq n'est pas installé
curl -s http://localhost:5000/v2/_catalog
```

### Vérifier une image spécifique

```bash
# Tags d'une image
curl -s http://localhost:5000/v2/test3/tags/list | jq

# Manifest d'une image
curl -s http://localhost:5000/v2/test3/manifests/latest
```

### Puller une image

```bash
# Depuis le registry local
docker pull localhost:5000/test3:latest

# Depuis une autre machine
docker pull <IP>:5000/test3:latest
```

### Pusher une image

```bash
# Tagger une image
docker tag mon-image:latest localhost:5000/mon-image:latest

# Pusher
docker push localhost:5000/mon-image:latest
```

## ⚙️ Configuration

### Dans docker-compose

Le registry est configuré dans `docker-compose-whanos.yml` :

```yaml
registry:
  image: registry:2
  ports:
    - "5000:5000"  # Port exposé
  volumes:
    - registry_data:/var/lib/registry
```

### Dans Jenkins

Les images sont automatiquement pushées vers :
- **Registry :** `localhost:5000`
- **Format :** `localhost:5000/<nom-projet>:latest`

## 🔍 Vérifier que le Registry fonctionne

```bash
# Test de connectivité
curl -I http://localhost:5000/v2/

# Devrait retourner : HTTP/1.1 200 OK
```

## 📊 Exemple d'utilisation

### Après un build Jenkins

1. **L'image est pushée** : `localhost:5000/test3:latest`

2. **Vérifier** :
   ```bash
   curl -s http://localhost:5000/v2/_catalog
   # Devrait afficher : {"repositories":["test3","test2","shell_whaonos",...]}
   ```

3. **Voir les tags** :
   ```bash
   curl -s http://localhost:5000/v2/test3/tags/list
   # Devrait afficher : {"name":"test3","tags":["latest"]}
   ```

4. **Puller l'image** :
   ```bash
   docker pull localhost:5000/test3:latest
   ```

## 🔐 Sécurité

⚠️ **Note** : Ce registry est non sécurisé (HTTP, pas HTTPS). Pour la production :
- Utiliser HTTPS
- Configurer l'authentification
- Utiliser un domaine avec certificat SSL

## 📝 API du Registry

Le Registry expose une API REST :

- `GET /v2/` - Vérifier la disponibilité
- `GET /v2/_catalog` - Lister tous les repositories
- `GET /v2/<name>/tags/list` - Lister les tags d'une image
- `GET /v2/<name>/manifests/<reference>` - Obtenir le manifest

