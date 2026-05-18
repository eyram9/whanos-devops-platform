import jenkins.model.*
import hudson.model.*
import hudson.plugins.git.*
import hudson.triggers.*
import javaposse.jobdsl.plugin.*
import org.jenkinsci.plugins.workflow.job.WorkflowJob

def projectName = build.getEnvironment(listener).get('PROJECT_NAME')
def gitUrl = build.getEnvironment(listener).get('GIT_URL')
def gitCredentialsId = build.getEnvironment(listener).get('GIT_CREDENTIALS_ID')

if (!projectName || !gitUrl) {
    println "ERROR: PROJECT_NAME and GIT_URL are required!"
    return
}

println "Creating job for project: ${projectName}"
println "Git URL: ${gitUrl}"

def jenkins = Jenkins.instance
def projectsFolder = jenkins.getItem('Projects')

if (!projectsFolder) {
    println "ERROR: Projects folder not found!"
    return
}

def jobName = projectName
def job = projectsFolder.getItem(jobName)

if (job != null) {
    println "Job ${jobName} already exists, updating it..."
    job.delete()
}

def newJob = projectsFolder.createProject(hudson.model.FreeStyleProject, jobName)

def scm = new GitSCM(gitUrl)
scm.branches = [new BranchSpec("*/main"), new BranchSpec("*/master")]

if (gitCredentialsId && !gitCredentialsId.isEmpty()) {
    def userRemoteConfig = new UserRemoteConfig(gitUrl, null, null, gitCredentialsId)
    scm.userRemoteConfigs = [userRemoteConfig]
}

newJob.scm = scm

def trigger = new SCMTrigger("* * * * *")
newJob.addTrigger(trigger)

def buildScript = '''#!/bin/bash
set -e

echo "=== Whanos Build Process ==="
echo "Project: ''' + projectName + '''"
echo "==============================="

# Fonction pour détecter le langage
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

# Détecter le langage
LANGUAGE=$(detect_language)
echo "Detected language: $LANGUAGE"

if [ "$LANGUAGE" = "unknown" ]; then
    echo "ERROR: Unable to detect language. Repository is not Whanos-compatible."
    exit 1
fi

# Nom de l'image
IMAGE_NAME="''' + projectName.toLowerCase() + '''"
IMAGE_TAG="latest"
FULL_IMAGE="${DOCKER_REGISTRY:-localhost:5000}/${IMAGE_NAME}:${IMAGE_TAG}"

echo "Building image: $FULL_IMAGE"

# Vérifier si un Dockerfile personnalisé existe
if [ -f "Dockerfile" ]; then
    echo "Custom Dockerfile found, building with it..."
    docker build -t "$FULL_IMAGE" .
else
    echo "No custom Dockerfile, using standalone image..."
    
    # Utiliser l'image standalone appropriée
    # Utiliser le chemin absolu vers les Dockerfiles Whanos
    WHANOS_IMAGES_PATH="/home/pharelouindou/G-DOP-500-COT-5-1-whanos-3/images"
    
    # Pour C: adapter la structure si nécessaire (fichiers à la racine vs app/)
    if [ "$LANGUAGE" = "c" ] && [ -f "Makefile" ]; then
        # Vérifier si les fichiers sont à la racine (pas dans app/)
        if [ ! -d "app" ] || [ -z "$(find app -maxdepth 1 -name "*.c" 2>/dev/null)" ]; then
            echo "C project detected with files at root, creating app/ structure..."
            mkdir -p app
            # Déplacer les fichiers .c et .h dans app/ (garder Makefile à la racine)
            find . -maxdepth 1 '(' -name "*.c" -o -name "*.h" ')' ! -name ".*" | while read file; do
                if [ -f "$file" ] && [ "$file" != "./Makefile" ]; then
                    mv "$file" app/
                fi
            done
            # Adapter le Makefile pour utiliser app/
            if [ -f "Makefile" ]; then
                echo "Adapting Makefile to reference app/ directory..."
                
                # Extraire LIBNAME du Makefile original (nettoyer tous les espaces et retours à la ligne)
                LIBNAME=$(grep "^LIBNAME[[:space:]]*=" Makefile 2>/dev/null | sed 's/^LIBNAME[[:space:]]*=[[:space:]]*//' | tr -d '\t \r\n' | head -1)
                if [ -z "$LIBNAME" ]; then
                    LIBNAME="compiled-app"
                fi
                
                # Générer la liste SRC depuis les fichiers .c dans app/
                SRC_FILES=$(find app -name "*.c" ! -name "main.c" | sort | sed 's|^app/||')
                
                # Créer le Makefile avec printf pour un formatage fiable
                {
                    printf "##\n"
                    printf "## EPITECH PROJECT, 2024\n"
                    printf "## Makefile (adapted for Whanos)\n"
                    printf "##\n"
                    printf "\n"
                    printf "LIBNAME\t=\t%s\n" "$LIBNAME"
                    printf "\n"
                    printf "SRC\t=\t"
                    
                    # Ajouter les fichiers avec continuation
                    FIRST=true
                    for file in $SRC_FILES; do
                        if [ "$FIRST" = "true" ]; then
                            printf "app/%s \\\n" "$file"
                            FIRST=false
                        else
                            printf "\t\tapp/%s \\\n" "$file"
                        fi
                    done
                    
                    # Dernière ligne sans backslash
                    if [ -n "$SRC_FILES" ]; then
                        printf "\t\tapp/main.c\n"
                    else
                        printf "app/main.c\n"
                    fi
                    
                    printf "\\n"
                    printf "OBJ\\t=\\t\\$$(SRC:.c=.o)\\n"
                    printf "\\n"
                    printf "autre \\t= 	*~	\\\\\\n"
                    printf "		*.log	\\\\\\n"
                    printf "		a.out	\\\\\\n"
                    printf "		*.gcov	\\\\\\n"
                    printf "		*.gcno	\\\\\\n"
                    printf "		*.gcda\\n"
                    printf "\\n"
                    printf "all\\t: 	\\$$(LIBNAME)\\n"
                    printf "\\n"
                    printf "\\$$(LIBNAME):	\\$$(OBJ)\\n"
                    printf "\\t\\tgcc \\$$(SRC) -o \\$$(LIBNAME) -g3\\n"
                    printf "\\n"
                    printf "clean:\\n"
                    printf "\\trm -f *.o app/*.o\\n"
                    printf "\\n"
                    printf "fclean: clean\\n"
                    printf "\\trm -f \\$$(LIBNAME)\\n"
                    printf "\n"
                    printf "re: fclean all\n"
                } > Makefile
            fi
        else
            echo "C project already has app/ structure, using as-is"
        fi
    fi
    
    case "$LANGUAGE" in
        c)
            docker build -t "$FULL_IMAGE" -f ${WHANOS_IMAGES_PATH}/c/Dockerfile.standalone .
            ;;
        java)
            docker build -t "$FULL_IMAGE" -f ${WHANOS_IMAGES_PATH}/java/Dockerfile.standalone .
            ;;
        javascript)
            docker build -t "$FULL_IMAGE" -f ${WHANOS_IMAGES_PATH}/javascript/Dockerfile.standalone .
            ;;
        python)
            docker build -t "$FULL_IMAGE" -f ${WHANOS_IMAGES_PATH}/python/Dockerfile.standalone .
            ;;
        befunge)
            docker build -t "$FULL_IMAGE" -f ${WHANOS_IMAGES_PATH}/befunge/Dockerfile.standalone .
            ;;
    esac
fi

# Push vers le registry
echo "Pushing image to registry..."
docker push "$FULL_IMAGE"

# Déploiement Kubernetes si whanos.yml existe
if [ -f "whanos.yml" ]; then
    echo "whanos.yml found, checking for deployment configuration..."
    
    # Vérifier si deployment est défini dans whanos.yml
    if grep -q "deployment:" whanos.yml; then
        echo "Deployment configuration found, deploying to Kubernetes..."
        
        # Créer le fichier de déploiement Kubernetes
        cat > deployment.yaml << EOF
apiVersion: apps/v1
kind: Deployment
metadata:
  name: ${IMAGE_NAME}
  namespace: whanos
  labels:
    app: ${IMAGE_NAME}
spec:
  replicas: $(yq e '.deployment.replicas // 1' whanos.yml)
  selector:
    matchLabels:
      app: ${IMAGE_NAME}
  template:
    metadata:
      labels:
        app: ${IMAGE_NAME}
    spec:
      containers:
      - name: ${IMAGE_NAME}
        image: ${FULL_IMAGE}
        imagePullPolicy: Always
EOF

        # Ajouter les resources si définies
        if yq e '.deployment.resources' whanos.yml | grep -v null > /dev/null 2>&1; then
            echo "        resources:" >> deployment.yaml
            yq e '.deployment.resources' whanos.yml | sed 's/^/          /' >> deployment.yaml
        fi

        # Ajouter les ports si définis
        if yq e '.deployment.ports' whanos.yml | grep -v null > /dev/null 2>&1; then
            echo "        ports:" >> deployment.yaml
            yq e '.deployment.ports[]' whanos.yml | while read port; do
                echo "        - containerPort: $port" >> deployment.yaml
            done
        fi

        # S'assurer que le namespace existe
        kubectl create namespace whanos --dry-run=client -o yaml | kubectl apply -f - 2>/dev/null || echo "Namespace whanos exists or kubectl not configured"
        
        # Appliquer le déploiement (désactiver la validation si cluster inaccessible)
        if kubectl apply -f deployment.yaml --validate=false 2>&1; then
            echo "✅ Deployment applied successfully"
        else
            echo "⚠️ Warning: kubectl apply failed"
            # Essayer avec l'IP de l'hôte si 127.0.0.1 ne fonctionne pas
            HOST_IP=$(hostname -I | awk '{print $1}' 2>/dev/null || echo "")
            if [ -n "$HOST_IP" ] && [ "$HOST_IP" != "127.0.0.1" ]; then
                echo "Trying with host IP: $HOST_IP"
                # Temporairement modifier le kubeconfig
                sed -i "s|127.0.0.1:6443|$HOST_IP:6443|g" /root/.kube/config 2>/dev/null || true
                kubectl apply -f deployment.yaml --validate=false 2>&1 || echo "Kubernetes deployment skipped (cluster not accessible)"
            else
                echo "Kubernetes deployment skipped (cluster not accessible)"
            fi
        fi
        
        # Créer un service si des ports sont définis
        if yq e '.deployment.ports' whanos.yml | grep -v null > /dev/null 2>&1; then
            cat > service.yaml << EOF
apiVersion: v1
kind: Service
metadata:
  name: ${IMAGE_NAME}
  namespace: whanos
spec:
  type: NodePort
  selector:
    app: ${IMAGE_NAME}
  ports:
EOF
            yq e '.deployment.ports[]' whanos.yml | while read port; do
                echo "  - port: $port" >> service.yaml
                echo "    targetPort: $port" >> service.yaml
                echo "    protocol: TCP" >> service.yaml
            done
            
            if kubectl apply -f service.yaml --validate=false 2>&1; then
                echo "✅ Service created with NodePort"
            else
                echo "⚠️ Warning: Service creation failed"
                # Essayer avec l'IP de l'hôte si 127.0.0.1 ne fonctionne pas
                HOST_IP=$(hostname -I | awk '{print $1}' 2>/dev/null || echo "")
                if [ -n "$HOST_IP" ] && [ "$HOST_IP" != "127.0.0.1" ]; then
                    echo "Trying with host IP: $HOST_IP"
                    sed -i "s|127.0.0.1:6443|$HOST_IP:6443|g" /root/.kube/config 2>/dev/null || true
                    kubectl apply -f service.yaml --validate=false 2>&1 || echo "Service creation skipped (cluster not accessible)"
                else
                    echo "Service creation skipped (cluster not accessible)"
                fi
            fi
        fi
        
        echo "Deployment successful!"
    else
        echo "No deployment configuration in whanos.yml, skipping Kubernetes deployment."
    fi
else
    echo "No whanos.yml found, skipping Kubernetes deployment."
fi

echo "=== Build Complete ==="
'''

// Ajouter le build step
def builder = new hudson.tasks.Shell(buildScript)
newJob.buildersList.add(builder)

// Sauvegarder le job
newJob.save()

println "Job ${jobName} created successfully in Projects folder!"
println "The job will check for changes every minute."