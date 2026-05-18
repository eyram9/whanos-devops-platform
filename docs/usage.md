# Utilisation de WHANOS

## Structure d'un dépôt compatible

Un dépôt WHANOS doit respecter la structure suivante :

```
your-repository/
├── app/                    # Code source de l'application
│   ├── main.c             # Pour C
│   ├── pom.xml            # Pour Java
│   ├── package.json       # Pour JavaScript
│   ├── requirements.txt   # Pour Python
│   └── main.bf            # Pour Befunge
├── Dockerfile             # Optionnel - pour personnaliser l'image
└── whanos.yml             # Optionnel - pour la configuration de déploiement
```

## Langages supportés

### C
- **Détection :** Présence d'un fichier `Makefile`
- **Compilation :** `make`
- **Exécution :** `./compiled-app`
- **Image de base :** `whanos-c`

### Java
- **Détection :** Présence d'un fichier `pom.xml`
- **Build :** `mvn package`
- **Exécution :** `java -jar target/app.jar`
- **Image de base :** `whanos-java`

### JavaScript
- **Détection :** Présence d'un fichier `package.json`
- **Dépendances :** `npm install`
- **Exécution :** `node .`
- **Image de base :** `whanos-javascript`

### Python
- **Détection :** Présence d'un fichier `requirements.txt`
- **Dépendances :** `pip install -r requirements.txt`
- **Exécution :** `python -m app`
- **Image de base :** `whanos-python`

### Befunge
- **Détection :** Présence d'un fichier `app/main.bf`
- **Exécution :** `befunge93 main.bf`
- **Image de base :** `whanos-befunge`

## Configuration avec whanos.yml

Le fichier `whanos.yml` permet de configurer le déploiement :

```yaml
deployment:
  replicas: 2                    # Nombre de répliques (défaut: 1)
  resources:                     # Ressources Kubernetes
    requests:
      memory: "64Mi"
      cpu: "250m"
    limits:
      memory: "128Mi"
      cpu: "500m"
  ports:                        # Ports à exposer
    - 8080
    - 3000
```

## Workflow de déploiement

1. **Push vers le dépôt :** Le webhook déclenche le build
2. **Détection automatique :** Analyse du contenu pour déterminer la technologie
3. **Containerisation :** Build de l'image Docker
4. **Push vers le registry :** Stockage de l'image
5. **Déploiement Kubernetes :** Si `whanos.yml` est présent

## Utilisation des images de base

Pour personnaliser l'environnement d'exécution, créez un `Dockerfile` :

```dockerfile
FROM whanos-python:latest

# Installer des dépendances supplémentaires
RUN pip install redis

# Copier le code de l'application
COPY app/ ./app/

# Définir la commande d'exécution
CMD ["python", "-m", "app"]
```

## Monitoring et logs

### Accéder aux logs d'une application

```bash
kubectl logs -f deployment/your-app-name -n whanos
```

### Vérifier le statut des pods

```bash
kubectl get pods -n whanos
```

### Accéder à l'application

```bash
kubectl port-forward service/your-app-service 8080:8080 -n whanos
```

## Exemples d'applications

### Application C simple

```c
// app/main.c
#include <stdio.h>

int main() {
    printf("Hello from WHANOS C!\n");
    return 0;
}
```

```makefile
# Makefile
compiled-app: app/main.c
	gcc -o compiled-app app/main.c
```

### Application Python Flask

```python
# app/__init__.py
from flask import Flask

app = Flask(__name__)

@app.route('/')
def hello():
    return 'Hello from WHANOS Python!'

if __name__ == '__main__':
    app.run(host='0.0.0.0', port=8080)
```

```txt
# requirements.txt
Flask==2.3.3
```

```yaml
# whanos.yml
deployment:
  replicas: 2
  ports:
    - 8080
  resources:
    requests:
      memory: "128Mi"
      cpu: "250m"
```
