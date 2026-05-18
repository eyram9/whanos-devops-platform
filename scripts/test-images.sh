#!/bin/bash

# Script de test des images Docker Whanos
# Vérifie que les images base et standalone affichent "Hello world!"

set -e

# Couleurs
GREEN='\033[0;32m'
RED='\033[0;31m'
YELLOW='\033[1;33m'
BLUE='\033[0;34m'
NC='\033[0m'

log() { echo -e "${GREEN}[TEST] $1${NC}"; }
error() { echo -e "${RED}[ERROR] $1${NC}"; }
warn() { echo -e "${YELLOW}[WARNING] $1${NC}"; }
info() { echo -e "${BLUE}[INFO] $1${NC}"; }

TEST_DIR="/tmp/whanos-image-tests"
rm -rf "$TEST_DIR"
mkdir -p "$TEST_DIR"

# Créer les applications de test "Hello world!"
create_test_apps() {
    log "Création des applications de test..."
    
    # C
    mkdir -p "$TEST_DIR/c-test/app"
    cat > "$TEST_DIR/c-test/Makefile" <<'EOF'
all:
	gcc app/main.c -o compiled-app
EOF
    echo 'int main() { printf("Hello world!\n"); return 0; }' > "$TEST_DIR/c-test/app/main.c"
    
    # Python
    mkdir -p "$TEST_DIR/python-test/app"
    cat > "$TEST_DIR/python-test/app/__init__.py" <<'EOF'
if __name__ == "__main__":
    print("Hello world!")
EOF
    touch "$TEST_DIR/python-test/requirements.txt"
    
    # JavaScript
    mkdir -p "$TEST_DIR/javascript-test/app"
    cat > "$TEST_DIR/javascript-test/package.json" <<'EOF'
{
  "name": "test-app",
  "version": "1.0.0",
  "main": "app/index.js"
}
EOF
    echo 'console.log("Hello world!");' > "$TEST_DIR/javascript-test/app/index.js"
    
    # Java
    mkdir -p "$TEST_DIR/java-test/app"
    cat > "$TEST_DIR/java-test/pom.xml" <<'EOF'
<?xml version="1.0" encoding="UTF-8"?>
<project>
    <modelVersion>4.0.0</modelVersion>
    <groupId>com.whanos</groupId>
    <artifactId>test-app</artifactId>
    <version>1.0</version>
    <properties>
        <maven.compiler.source>21</maven.compiler.source>
        <maven.compiler.target>21</maven.compiler.target>
    </properties>
</project>
EOF
    mkdir -p "$TEST_DIR/java-test/app/src/main/java/com/whanos"
    cat > "$TEST_DIR/java-test/app/src/main/java/com/whanos/App.java" <<'EOF'
package com.whanos;
public class App {
    public static void main(String[] args) {
        System.out.println("Hello world!");
    }
}
EOF
    
    # Befunge
    mkdir -p "$TEST_DIR/befunge-test/app"
    echo '"!dlrow olleH" ,,,,,,,,,,, @' > "$TEST_DIR/befunge-test/app/main.bf"
}

# Tester une image base
test_base_image() {
    local lang=$1
    local image="whanos-${lang}"
    
    info "Test image base: $image"
    
    if ! docker images | grep -q "$image"; then
        error "Image $image non trouvée"
        return 1
    fi
    
    # Pour les images base, on teste qu'elles peuvent compiler/exécuter un Hello world
    case "$lang" in
        c)
            docker run --rm -v "$TEST_DIR/c-test:/workspace" "$image" \
                bash -c "cd /workspace && gcc app/main.c -o test && ./test" | grep -q "Hello world!" && \
                log "✅ Image base $image OK" || error "❌ Image base $image échoue"
            ;;
        python)
            docker run --rm -v "$TEST_DIR/python-test:/workspace" "$image" \
                bash -c "cd /workspace && python app/__init__.py" | grep -q "Hello world!" && \
                log "✅ Image base $image OK" || error "❌ Image base $image échoue"
            ;;
        javascript)
            docker run --rm -v "$TEST_DIR/javascript-test:/workspace" "$image" \
                bash -c "cd /workspace && node app/index.js" | grep -q "Hello world!" && \
                log "✅ Image base $image OK" || error "❌ Image base $image échoue"
            ;;
        java)
            docker run --rm -v "$TEST_DIR/java-test:/workspace" "$image" \
                bash -c "cd /workspace/app && javac src/main/java/com/whanos/App.java && java -cp src/main/java com.whanos.App" | grep -q "Hello world!" && \
                log "✅ Image base $image OK" || error "❌ Image base $image échoue"
            ;;
        befunge)
            docker run --rm -v "$TEST_DIR/befunge-test:/workspace" "$image" \
                bash -c "cd /workspace && befunge app/main.bf" | grep -q "Hello world!" && \
                log "✅ Image base $image OK" || error "❌ Image base $image échoue"
            ;;
    esac
}

# Tester une image standalone
test_standalone_image() {
    local lang=$1
    local image="whanos-${lang}"
    
    info "Test image standalone: $image"
    
    # Build l'image standalone avec l'app de test
    case "$lang" in
        c)
            cd "$TEST_DIR/c-test"
            docker build -t "${image}-test" -f /home/pharelouindou/G-DOP-500-COT-5-1-whanos-3/images/c/Dockerfile.standalone . > /dev/null 2>&1
            docker run --rm "${image}-test" 2>/dev/null | grep -q "Hello world!" && \
                log "✅ Image standalone $image OK" || error "❌ Image standalone $image échoue"
            docker rmi "${image}-test" > /dev/null 2>&1
            ;;
        python)
            cd "$TEST_DIR/python-test"
            docker build -t "${image}-test" -f /home/pharelouindou/G-DOP-500-COT-5-1-whanos-3/images/python/Dockerfile.standalone . > /dev/null 2>&1
            docker run --rm "${image}-test" 2>/dev/null | grep -q "Hello world!" && \
                log "✅ Image standalone $image OK" || error "❌ Image standalone $image échoue"
            docker rmi "${image}-test" > /dev/null 2>&1
            ;;
        javascript)
            cd "$TEST_DIR/javascript-test"
            docker build -t "${image}-test" -f /home/pharelouindou/G-DOP-500-COT-5-1-whanos-3/images/javascript/Dockerfile.standalone . > /dev/null 2>&1
            docker run --rm "${image}-test" 2>/dev/null | grep -q "Hello world!" && \
                log "✅ Image standalone $image OK" || error "❌ Image standalone $image échoue"
            docker rmi "${image}-test" > /dev/null 2>&1
            ;;
        java)
            cd "$TEST_DIR/java-test"
            docker build -t "${image}-test" -f /home/pharelouindou/G-DOP-500-COT-5-1-whanos-3/images/java/Dockerfile.standalone . > /dev/null 2>&1
            docker run --rm "${image}-test" 2>/dev/null | grep -q "Hello world!" && \
                log "✅ Image standalone $image OK" || error "❌ Image standalone $image échoue"
            docker rmi "${image}-test" > /dev/null 2>&1
            ;;
        befunge)
            cd "$TEST_DIR/befunge-test"
            docker build -t "${image}-test" -f /home/pharelouindou/G-DOP-500-COT-5-1-whanos-3/images/befunge/Dockerfile.standalone . > /dev/null 2>&1
            docker run --rm "${image}-test" 2>/dev/null | grep -q "Hello world!" && \
                log "✅ Image standalone $image OK" || error "❌ Image standalone $image échoue"
            docker rmi "${image}-test" > /dev/null 2>&1
            ;;
    esac
}

# Main
main() {
    echo "🧪 Tests des Images Docker Whanos"
    echo "===================================="
    echo ""
    
    create_test_apps
    
    echo ""
    log "Tests des images BASE:"
    for lang in c python javascript java befunge; do
        test_base_image "$lang" || true
    done
    
    echo ""
    log "Tests des images STANDALONE:"
    for lang in c python javascript java befunge; do
        test_standalone_image "$lang" || true
    done
    
    echo ""
    info "Nettoyage..."
    rm -rf "$TEST_DIR"
    
    echo ""
    log "Tests terminés !"
}

main

