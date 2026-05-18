# ☸️ Documentation Technique - Kubernetes Whanos

## Vue d'ensemble

Kubernetes est l'orchestrateur de conteneurs qui gère le déploiement, la mise à l'échelle et la gestion des applications Whanos. L'intégration permet un déploiement automatique depuis Jenkins avec configuration déclarative via `whanos.yml`.

## Architecture Kubernetes

### Topologie du cluster

```
┌─────────────────────────────────────────────────────┐
│              Cluster Kubernetes                     │
├─────────────────────────────────────────────────────┤
│                                                     │
│  ┌──────────────────────┐                          │
│  │   Master Node        │                          │
│  │                      │                          │
│  │  - API Server        │                          │
│  │  - etcd              │                          │
│  │  - Controller        │                          │
│  │  - Scheduler         │                          │
│  └──────────┬───────────┘                          │
│             │                                        │
│  ┌──────────▼───────────┐  ┌─────────────────────┐ │
│  │   Worker Node 1      │  │   Worker Node 2     │ │
│  │                      │  │                     │ │
│  │  - Kubelet           │  │  - Kubelet          │ │
│  │  - Kube-proxy        │  │  - Kube-proxy       │ │
│  │  - Container Runtime │  │  - Container Runtime│ │
│  │  - Pods Whanos       │  │  - Pods Whanos      │ │
│  └──────────────────────┘  └─────────────────────┘ │
│                                                     │
└─────────────────────────────────────────────────────┘
```

### Composants déployés

#### 1. Namespace

**Nom** : `whanos-apps` (configurable)

**Création** :
```yaml
apiVersion: v1
kind: Namespace
metadata:
  name: whanos-apps
  labels:
    name: whanos-apps
```

**Utilité** :
- Isolation des ressources Whanos
- Organisation logique
- RBAC par namespace

#### 2. Registry Secret

**Objectif** : Authentification pour pull d'images depuis le registry privé

**Type** : `kubernetes.io/dockerconfigjson`

**Création** :
```bash
kubectl create secret docker-registry registry-credentials \
    --docker-server=registry-ip:5000 \
    --docker-username=admin \
    --docker-password=password \
    --namespace=whanos-apps
```

**Utilisation** :
- Automatique dans les Deployments via `imagePullSecrets`

## Déploiement avec Ansible

### Méthode de déploiement

**Outil** : Kubespray (recommandé) ou kubeadm

**Rôle Ansible** : `ansible/roles/kubernetes/`

**Configuration** :
- **CNI** : Calico (par défaut)
- **Container Runtime** : containerd
- **Version Kubernetes** : v1.28+ (configurable)

### Playbook Ansible

**Fichier** : `ansible/playbooks/deploy.yml`

**Étapes** :
1. Installation des dépendances Kubespray
2. Génération de l'inventaire Kubespray
3. Déploiement du cluster
4. Configuration du kubeconfig
5. Création du namespace Whanos
6. Configuration des secrets registry

## Configuration whanos.yml

### Structure complète

```yaml
deployment:
  # Nombre de répliques (pods)
  replicas: 3
  
  # Ports à exposer
  ports:
    - 5000
    - 8080
  
  # Ressources (CPU/Memory)
  resources:
    requests:
      memory: "128Mi"
      cpu: "100m"
    limits:
      memory: "512Mi"
      cpu: "500m"
  
  # Variables d'environnement (optionnel)
  env:
    - name: ENV_VAR
      value: "value"
  
  # Health checks (optionnel)
  livenessProbe:
    httpGet:
      path: /health
      port: 5000
    initialDelaySeconds: 30
    periodSeconds: 10
```

### Parsing par deploy-k8s.py

**Fichier** : `scripts/deploy-k8s.py`

**Fonction de parsing** :
```python
def load_whanos_config(whanos_file):
    with open(whanos_file, 'r') as f:
        config = yaml.safe_load(f)
    return config.get('deployment', {})
```

**Valeurs par défaut** :
- `replicas`: 1
- `ports`: []
- `resources`: {}

## Génération des manifests Kubernetes

### Script Python : deploy-to-k8s.py

**Localisation** : `/var/jenkins_home/scripts/deploy-to-k8s.py`

**Fonctionnalités principales** :

#### 1. Création du Deployment

```python
def create_k8s_manifest(project_name, image_name, deployment_config):
    deployment = {
        'apiVersion': 'apps/v1',
        'kind': 'Deployment',
        'metadata': {
            'name': project_name,
            'namespace': 'whanos-apps',
            'labels': {'app': project_name}
        },
        'spec': {
            'replicas': deployment_config.get('replicas', 1),
            'selector': {
                'matchLabels': {'app': project_name}
            },
            'template': {
                'metadata': {
                    'labels': {'app': project_name}
                },
                'spec': {
                    'containers': [{
                        'name': project_name,
                        'image': image_name,
                        'ports': [
                            {'containerPort': port} 
                            for port in deployment_config.get('ports', [])
                        ],
                        'resources': deployment_config.get('resources', {})
                    }],
                    'imagePullSecrets': [
                        {'name': 'registry-credentials'}
                    ]
                }
            }
        }
    }
    return deployment
```

**Caractéristiques** :
- **Labels** : `app: {project_name}` pour sélection
- **Selector** : Correspondance avec les labels
- **imagePullSecrets** : Authentification registry
- **Resources** : Limites CPU/Memory

#### 2. Création du Service

```python
if ports:
    service = {
        'apiVersion': 'v1',
        'kind': 'Service',
        'metadata': {
            'name': f'{project_name}-service',
            'namespace': 'whanos-apps',
            'labels': {'app': project_name}
        },
        'spec': {
            'selector': {'app': project_name},
            'ports': [
                {
                    'port': port,
                    'targetPort': port,
                    'protocol': 'TCP'
                } for port in ports
            ],
            'type': 'LoadBalancer'  # Ou ClusterIP selon config
        }
    }
```

**Types de Service** :
- **LoadBalancer** : Exposition externe (par défaut)
- **ClusterIP** : Accessible uniquement dans le cluster
- **NodePort** : Exposition sur un port de chaque node

#### 3. Application avec kubectl

```python
def apply_k8s_manifest(manifest, name):
    # Écrire le manifest temporaire
    manifest_file = f'/tmp/{name}.yaml'
    with open(manifest_file, 'w') as f:
        yaml.dump(manifest, f)
    
    # Appliquer
    result = subprocess.run(
        ['kubectl', 'apply', '-f', manifest_file],
        capture_output=True, text=True
    )
    
    # Nettoyer
    os.unlink(manifest_file)
    return result.returncode == 0
```

**Commande kubectl** :
```bash
kubectl apply -f /tmp/deployment.yaml
```

**Comportement** :
- Crée si n'existe pas
- Met à jour si existe déjà (rolling update)

### Template Kubernetes (alternative)

**Fichier** : `kubernetes/deployment-template.yaml`

**Format** : Template Helm (Go templates)

**Utilisation** :
```bash
helm template . \
    --set appName=my-app \
    --set image=registry:5000/my-app:latest \
    --set replicas=3
```

**Avantages** :
- Paramétrage facile
- Réutilisable
- Intégration Helm possible

## Déploiement automatique

### Flux depuis Jenkins

```
Jenkins Build
    │
    ├─► Build Docker Image
    │
    ├─► Push to Registry
    │
    └─► deploy-k8s.py
            │
            ├─► Parse whanos.yml
            │
            ├─► Generate Deployment
            │
            ├─► Generate Service (si ports)
            │
            ├─► kubectl apply
            │
            └─► Wait for rollout
```

### Exécution du script

**Commande** :
```bash
python3 deploy-to-k8s.py \
    --project "mon-app" \
    --image "localhost:5000/mon-app:latest" \
    --config "whanos.yml" \
    --namespace "whanos-apps"
```

**Arguments** :
- `--project` : Nom du projet (nom du deployment)
- `--image` : Image Docker complète avec registry
- `--config` : Chemin vers whanos.yml
- `--namespace` : Namespace Kubernetes

### Vérification du déploiement

**Attente du rollout** :
```python
subprocess.run([
    'kubectl', 'rollout', 'status',
    f'deployment/{project_name}',
    '-n', 'whanos-apps',
    '--timeout=300s'
])
```

**Vérifications** :
1. **Pods en cours** :
   ```bash
   kubectl get pods -n whanos-apps -l app=mon-app
   ```

2. **Statut du déploiement** :
   ```bash
   kubectl get deployment mon-app -n whanos-apps
   ```

3. **Service** :
   ```bash
   kubectl get service mon-app-service -n whanos-apps
   ```

4. **Logs** :
   ```bash
   kubectl logs -n whanos-apps deployment/mon-app
   ```

## Gestion des ressources

### Ressources CPU/Memory

**Définition dans whanos.yml** :
```yaml
resources:
  requests:
    memory: "128Mi"
    cpu: "100m"
  limits:
    memory: "512Mi"
    cpu: "500m"
```

**Unités** :
- **Memory** : Mi (Mebibytes), Gi (Gibibytes)
- **CPU** : m (millicores), 1 = 1000m

**Comportement** :
- **requests** : Réservation minimale garantie
- **limits** : Maximum autorisé (throttling si dépassé)

### Mise à l'échelle (Scaling)

**Manuel** :
```bash
kubectl scale deployment mon-app \
    --replicas=5 \
    -n whanos-apps
```

**Automatique (HPA)** :
```yaml
apiVersion: autoscaling/v2
kind: HorizontalPodAutoscaler
metadata:
  name: mon-app-hpa
spec:
  scaleTargetRef:
    apiVersion: apps/v1
    kind: Deployment
    name: mon-app
  minReplicas: 2
  maxReplicas: 10
  metrics:
  - type: Resource
    resource:
      name: cpu
      target:
        type: Utilization
        averageUtilization: 70
```

## Exposition des services

### Service LoadBalancer

**Configuration automatique** si ports définis :
```yaml
spec:
  type: LoadBalancer
  ports:
    - port: 5000
      targetPort: 5000
```

**Accès** :
- **External IP** : Attribuée automatiquement (selon cloud provider)
- **NodePort** : Accessible via `<node-ip>:<node-port>`

### Ingress (optionnel)

**Configuration** :
```yaml
apiVersion: networking.k8s.io/v1
kind: Ingress
metadata:
  name: whanos-ingress
  namespace: whanos-apps
spec:
  ingressClassName: nginx
  rules:
  - host: mon-app.whanos.local
    http:
      paths:
      - path: /
        pathType: Prefix
        backend:
          service:
            name: mon-app-service
            port:
              number: 5000
```

**Prérequis** : Ingress Controller installé (nginx, traefik, etc.)

## Rollout et updates

### Rolling Update (par défaut)

**Comportement** :
- Création progressive des nouveaux pods
- Arrêt progressif des anciens pods
- Zero downtime si possible

**Stratégie** :
```yaml
spec:
  strategy:
    type: RollingUpdate
    rollingUpdate:
      maxSurge: 1
      maxUnavailable: 0
```

**Avantages** :
- Disponibilité continue
- Rollback facile

### Rollback

**Commander** :
```bash
kubectl rollout undo deployment/mon-app -n whanos-apps
```

**Historique** :
```bash
kubectl rollout history deployment/mon-app -n whanos-apps
```

**Rollback vers version spécifique** :
```bash
kubectl rollout undo deployment/mon-app \
    --to-revision=2 \
    -n whanos-apps
```

## Monitoring et observabilité

### Logs

**Consultation** :
```bash
# Logs d'un pod spécifique
kubectl logs <pod-name> -n whanos-apps

# Logs d'un deployment
kubectl logs -n whanos-apps deployment/mon-app

# Logs avec follow (streaming)
kubectl logs -f -n whanos-apps deployment/mon-app

# Logs des derniers pods (multi-replicas)
kubectl logs -n whanos-apps -l app=mon-app --tail=100
```

### Événements

**Consultation** :
```bash
kubectl get events -n whanos-apps --sort-by='.lastTimestamp'
```

**Utilité** :
- Dépannage des erreurs
- Suivi des déploiements
- Alertes sur problèmes

### Métriques

**Via kubectl** :
```bash
kubectl top pods -n whanos-apps
kubectl top nodes
```

**Outils additionnels** :
- **Prometheus** : Collecte de métriques
- **Grafana** : Visualisation
- **Jaeger** : Tracing distribué

## Health Checks

### Liveness Probe

**Objectif** : Détecter si le conteneur est en vie

**Configuration dans whanos.yml** :
```yaml
deployment:
  livenessProbe:
    httpGet:
      path: /health
      port: 5000
    initialDelaySeconds: 30
    periodSeconds: 10
    timeoutSeconds: 5
    failureThreshold: 3
```

**Comportement** :
- Échec → Redémarrage du conteneur

### Readiness Probe

**Objectif** : Détecter si le conteneur est prêt à recevoir du trafic

**Configuration** :
```yaml
deployment:
  readinessProbe:
    httpGet:
      path: /ready
      port: 5000
    initialDelaySeconds: 10
    periodSeconds: 5
```

**Comportement** :
- Échec → Retrait du Service (pas de trafic)

## Sécurité

### RBAC (Role-Based Access Control)

**Namespace-level** :
```yaml
apiVersion: rbac.authorization.k8s.io/v1
kind: Role
metadata:
  namespace: whanos-apps
  name: whanos-deployer
rules:
- apiGroups: ["apps"]
  resources: ["deployments", "services"]
  verbs: ["get", "list", "create", "update", "patch"]
```

**ServiceAccount** :
```yaml
apiVersion: v1
kind: ServiceAccount
metadata:
  name: whanos-sa
  namespace: whanos-apps
```

### Network Policies (optionnel)

**Isolation réseau** :
```yaml
apiVersion: networking.k8s.io/v1
kind: NetworkPolicy
metadata:
  name: whanos-network-policy
  namespace: whanos-apps
spec:
  podSelector:
    matchLabels:
      app: mon-app
  policyTypes:
  - Ingress
  - Egress
  ingress:
  - from:
    - namespaceSelector:
        matchLabels:
          name: whanos-apps
    ports:
    - protocol: TCP
      port: 5000
```

## Troubleshooting

### Pods en CrashLoopBackOff

**Diagnostic** :
```bash
# Logs du pod
kubectl logs <pod-name> -n whanos-apps

# Description détaillée
kubectl describe pod <pod-name> -n whanos-apps

# Événements
kubectl get events -n whanos-apps --field-selector involvedObject.name=<pod-name>
```

**Causes courantes** :
- Image non trouvée (registry inaccessible)
- Erreur d'exécution dans le conteneur
- Ressources insuffisantes

### ImagePullBackOff

**Problème** : Impossible de pull l'image

**Solutions** :
1. Vérifier le registry secret :
   ```bash
   kubectl get secret registry-credentials -n whanos-apps
   ```

2. Vérifier l'accès au registry :
   ```bash
   kubectl run test --image=registry:5000/test --dry-run=client -o yaml
   ```

3. Vérifier le nom de l'image :
   - Doit inclure le registry : `localhost:5000/app:latest`

### Service non accessible

**Diagnostic** :
```bash
# Vérifier le service
kubectl get svc -n whanos-apps

# Vérifier les endpoints
kubectl get endpoints -n whanos-apps

# Vérifier les pods
kubectl get pods -n whanos-apps -l app=mon-app
```

**Causes** :
- Pas de pods running
- Labels ne correspondent pas
- Ports incorrects

## Maintenance

### Mise à jour d'une application

**Processus automatique** :
1. Nouveau build dans Jenkins
2. Nouvelle image pushée vers registry
3. `kubectl apply` avec nouvelle image
4. Rolling update automatique

**Mise à jour manuelle** :
```bash
kubectl set image deployment/mon-app \
    mon-app=registry:5000/mon-app:v2 \
    -n whanos-apps
```

### Suppression d'une application

**Commande** :
```bash
kubectl delete deployment mon-app -n whanos-apps
kubectl delete service mon-app-service -n whanos-apps
```

**Nettoyage complet** :
```bash
# Tout dans le namespace
kubectl delete all -l app=mon-app -n whanos-apps
```

### Backup

**Exports des ressources** :
```bash
# Export d'un deployment
kubectl get deployment mon-app -n whanos-apps -o yaml > backup.yaml

# Export de tout le namespace
kubectl get all -n whanos-apps -o yaml > whanos-backup.yaml
```

## Intégration avec le pipeline

### Déploiement depuis Jenkins

**Script intégré** :
```bash
# Dans build-and-deploy.sh
if [ -f "whanos.yml" ]; then
    python3 /var/jenkins_home/scripts/deploy-to-k8s.py \
        --project "${PROJECT_NAME}" \
        --image "${REGISTRY}/${PROJECT_NAME}:latest" \
        --config whanos.yml \
        --namespace "${WHANOS_NAMESPACE}"
fi
```

### Configuration kubectl dans Jenkins

**Méthode** :
- Copie du kubeconfig depuis le master Kubernetes
- Placement dans `/var/jenkins_home/.kube/config`
- Permissions appropriées

**Vérification** :
```bash
docker exec jenkins kubectl get nodes
```

## Best Practices

### Ressources

- Toujours définir requests et limits
- Utiliser des valeurs réalistes selon l'application
- Monitorer l'utilisation réelle

### Réplicas

- Minimum 2 pour haute disponibilité
- Maximum selon capacité du cluster
- Utiliser HPA pour scaling automatique

### Health Checks

- Toujours implémenter /health endpoint
- Configurer liveness et readiness probes
- Tester les timeouts

### Labels

- Utiliser des labels cohérents
- Facilite la sélection et le monitoring
- Convention : `app: {project-name}`

---

**Dernière mise à jour** : Novembre 2025  
**Version** : 1.0



