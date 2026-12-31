# Integración de MediBot-API (Azure Container Apps + Cloudflare Worker `portfolio`)

Esta guía resume el aprovisionamiento único en **Azure for Students**, los secretos de **GitHub Actions** y la integración en el Worker **`portfolio`** (`www.rodrigodiazq.com/medibot/`).

---

## 1. Aprovisionamiento único en Azure Container Apps (`minReplicas: 0`, `maxReplicas: 1`)

```bash
# 1. Inicia sesión en tu cuenta Azure for Students
az login

# 2. Variables de despliegue (ajusta región y usuario de Docker Hub si hace falta)
RG="rg-medibot"
LOC="spaincentral" # o westeurope
ENV_NAME="env-medibot"
APP_NAME="medibot-api"
DOCKERHUB_USER="<tu-usuario-dockerhub>"
ORIGIN_SECRET="$(openssl rand -hex 32)"

echo "Guarda este MEDIBOT_ORIGIN_SECRET para Cloudflare:"
echo "$ORIGIN_SECRET"

# 3. Crear Resource Group y Container Apps Environment
az group create --name "$RG" --location "$LOC"
az containerapp env create \
  --name "$ENV_NAME" \
  --resource-group "$RG" \
  --location "$LOC"

# 4. Crear la Container App (Consumption: escala a 0 y máximo 1 réplica para afinidad H2)
az containerapp create \
  --name "$APP_NAME" \
  --resource-group "$RG" \
  --environment "$ENV_NAME" \
  --image "docker.io/${DOCKERHUB_USER}/medibot-api:latest" \
  --target-port 8080 \
  --ingress external \
  --cpu 0.5 \
  --memory 1.0Gi \
  --min-replicas 0 \
  --max-replicas 1 \
  --secrets "origin-secret=${ORIGIN_SECRET}" \
  --env-vars \
    "PORT=8080" \
    "SPRING_PROFILES_ACTIVE=prod" \
    "MEDIBOT_ORIGIN_SECRET=secretref:origin-secret"

# 5. Obtener la URL HTTPS del origen en Azure (para MEDIBOT_AZURE_ORIGIN_URL)
az containerapp show \
  --name "$APP_NAME" \
  --resource-group "$RG" \
  --query "properties.configuration.ingress.fqdn" -o tsv
```

> **Service Principal para GitHub Actions (`AZURE_CREDENTIALS`)**:
> ```bash
> SUB_ID=$(az account show --query id -o tsv)
> az ad sp create-for-rbac \
>   --name "github-actions-medibot" \
>   --role contributor \
>   --scopes "/subscriptions/${SUB_ID}/resourceGroups/${RG}" \
>   --sdk-auth
> ```
> Copia el JSON completo como secreto `AZURE_CREDENTIALS` en GitHub.

---

## 2. Secretos en GitHub (`rodrivva/MediBot-API` → Settings → Secrets → Actions)

| Secreto | Valor |
| --- | --- |
| `DOCKERHUB_USERNAME` | Tu usuario de Docker Hub |
| `DOCKERHUB_TOKEN` | Access Token de Docker Hub (Read & Write) |
| `AZURE_CREDENTIALS` | JSON devuelto por `az ad sp create-for-rbac ... --sdk-auth` |
| `AZURE_RESOURCE_GROUP` | `rg-medibot` |
| `AZURE_CONTAINER_APP_NAME` | `medibot-api` |

---

## 3. Integración en el Worker `portfolio` (`www.rodrigodiazq.com/medibot/`)

### 3.1. Secretos en Wrangler

```bash
npx wrangler secret put MEDIBOT_AZURE_ORIGIN_URL --name portfolio
# Valor: https://<fqdn-de-azurecontainerapps.io> (sin barra final)

npx wrangler secret put MEDIBOT_ORIGIN_SECRET --name portfolio
# Valor: el mismo ORIGIN_SECRET generado en el paso 1
```

### 3.2. Rutas del proxy (`/medibot/*`)

- `GET /medibot` → redirección `301` a `/medibot/` (necesaria para que `./css/styles.css`, `./js/app.js` y `./assets/logo.png` resuelvan bien).
- `/medibot/h2-console*` → `404 Not Found` en el edge.
- `/medibot/api/*` y `/medibot/health` → proxy hacia `MEDIBOT_AZURE_ORIGIN_URL` quitando el prefijo `/medibot`, enviando `X-Origin-Verify`, reescribiendo `Set-Cookie` a `Path=/medibot` y respondiendo `503 WAKING_UP` si Azure está despertando.
- Resto de `/medibot/*` → assets estáticos de `src/main/resources/static/` servidos desde el Worker `portfolio`.
