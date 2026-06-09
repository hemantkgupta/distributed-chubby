# Kubernetes Sketch

Chubby is a fixed-size CP cell, so the deployment sketch uses a five-replica StatefulSet and
a headless service. Do not attach an HPA to the cell. Scale by creating more cells and routing
namespaces deliberately, not by changing replica count under one Paxos group.

Apply order:

```bash
kubectl apply -f namespace.yaml
kubectl apply -f headless-service.yaml
kubectl apply -f statefulset.yaml
kubectl apply -f pdb.yaml
kubectl apply -f network-policy.yaml
```

The current Java repo is in-process and does not yet expose TCP. These manifests are the
target shape once `chubby-wire` is connected to client and replica servers.
