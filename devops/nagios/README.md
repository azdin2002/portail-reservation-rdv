# Nagios - Kubernetes Monitoring

Nagios Core is installed on Ubuntu WSL, outside the Minikube cluster.

## Architecture

Nagios Core monitors the Minikube Kubernetes cluster using kubectl
and a dedicated Kubernetes ServiceAccount with read-only RBAC permissions.

## Files

- plugins/check_kubernetes: checks Kubernetes nodes and pods.
- conf/kubernetes.cfg: Nagios commands and service definitions.

## Installation

Copy the plugin:

sudo install -o root -g root -m 755 \
  plugins/check_kubernetes \
  /usr/lib/nagios/plugins/check_kubernetes

Copy the Nagios configuration:

sudo install -o root -g root -m 644 \
  conf/kubernetes.cfg \
  /etc/nagios4/conf.d/kubernetes.cfg

Validate and restart Nagios:

sudo nagios4 -v /etc/nagios4/nagios.cfg
sudo systemctl restart nagios4

## Current checks

- Kubernetes Node: verifies that Kubernetes nodes are Ready.
- Kubernetes Pods: detects unhealthy pods across namespaces.

## Security

The Kubernetes kubeconfig and ServiceAccount token are stored
locally at /var/lib/nagios/.kube/config.

Never commit kubeconfig files, tokens, passwords or Kubernetes secrets
to this repository.

The current ServiceAccount token has a limited lifetime and requires
renewal.
