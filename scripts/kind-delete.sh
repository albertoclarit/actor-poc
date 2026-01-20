#!/bin/bash

set -e

CLUSTER_NAME="settlement-cluster"

echo "=== Deleting Kind Cluster ==="

# Check if kind is installed
if ! command -v kind &> /dev/null; then
    echo "Error: kind is not installed."
    exit 1
fi

# Check if cluster exists
if ! kind get clusters 2>/dev/null | grep -q "^${CLUSTER_NAME}$"; then
    echo "Cluster '${CLUSTER_NAME}' does not exist."
    exit 0
fi

# Delete cluster
echo "Deleting cluster '${CLUSTER_NAME}'..."
kind delete cluster --name ${CLUSTER_NAME}

echo ""
echo "=== Cluster '${CLUSTER_NAME}' deleted successfully ==="
