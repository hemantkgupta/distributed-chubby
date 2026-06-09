# Local Compose

This repo currently runs as an in-process teaching cell. A Docker Compose topology would add
process boundaries before the TCP transport exists, so local execution is intentionally:

```bash
gradle build --console=plain
gradle :chubby-tools:run --args="/hello"
```

The production-shaped deployment sketch is under `deploy/k8s/`.
