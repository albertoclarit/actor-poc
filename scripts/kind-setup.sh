#!/bin/bash

set -e

CLUSTER_NAME="settlement-cluster"

echo "=== Settlement Service - Kind Cluster Setup ==="

# Check if kind is installed
if ! command -v kind &> /dev/null; then
    echo "Error: kind is not installed. Install it from https://kind.sigs.k8s.io/"
    exit 1
fi

# Check if cluster already exists
if kind get clusters 2>/dev/null | grep -q "^${CLUSTER_NAME}$"; then
    echo "Cluster '${CLUSTER_NAME}' already exists."
    read -p "Do you want to delete and recreate it? (y/n): " -n 1 -r
    echo
    if [[ $REPLY =~ ^[Yy]$ ]]; then
        echo "Deleting existing cluster..."
        kind delete cluster --name ${CLUSTER_NAME}
    else
        echo "Using existing cluster."
        kubectl cluster-info --context kind-${CLUSTER_NAME}
        exit 0
    fi
fi

# Create kind cluster with extra port mappings
echo "Creating Kind cluster '${CLUSTER_NAME}'..."
cat <<EOF | kind create cluster --name ${CLUSTER_NAME} --config=-
kind: Cluster
apiVersion: kind.x-k8s.io/v1alpha4
nodes:
- role: control-plane
  extraPortMappings:
  - containerPort: 30080
    hostPort: 38080
    protocol: TCP
  - containerPort: 30551
    hostPort: 32551
    protocol: TCP
- role: worker
- role: worker
EOF

# Set kubectl context
kubectl cluster-info --context kind-${CLUSTER_NAME}

# Create namespace
echo "Creating namespace 'settlement'..."
kubectl apply -f k8s/namespace.yaml

# Apply secrets and configmap
echo "Applying secrets and configmap..."
kubectl apply -f k8s/secret.yaml
kubectl apply -f k8s/configmap.yaml
kubectl apply -f k8s/rbac.yaml

echo ""
echo "=== Kind cluster '${CLUSTER_NAME}' is ready! ==="
echo ""
echo "Next steps:"
echo "  1. Make sure your local MySQL is running and accessible"
echo "  2. Run: skaffold dev"
echo ""
echo "Service will be available at: http://localhost:38081"
echo ""
echo "To delete the cluster later:"
echo "  ./scripts/kind-delete.sh"
