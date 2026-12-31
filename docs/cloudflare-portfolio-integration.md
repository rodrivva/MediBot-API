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

# 3. Crear Resource Group y Container Apps Environment (--logs-destination none evita el error en entornos express y ahorra costes de Log Analytics)
az group create --name "$RG" --location "$LOC"
az containerapp env create \
  --name "$ENV_NAME" \
  --resource-group "$RG" \
  --location "$LOC" \
  --logs-destination none

# 4. Crear la Container App (Consumption: escala a 0 y máximo 1 réplica para afinidad H2)
# Nota: si todavía no has subido tu imagen a Docker Hub, usa temporalmente
# --image "mcr.microsoft.com/k8se/quickstart:latest" y el primer push de GitHub Actions la sustituirá.
az containerapp create \
  --name "$APP_NAME" \
  --resource-group "$RG" \
  --environment "$ENV_NAME" \
  --image "docker.io/${DOCKERHUB_USER}/medibot-api:latest" \
  --registry-server "docker.io" \
  --registry-username "$DOCKERHUB_USER" \
  --registry-password "<tu-dockerhub-token>" \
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

> **Identidad OIDC sin permisos de Entra ID (compatible con Azure for Students)**:
> ```bash
> RG="rg-medibot"
> LOC="spaincentral"
> ID_NAME="id-github-medibot"
>
> az identity create --name "$ID_NAME" --resource-group "$RG" --location "$LOC"
>
> az identity federated-credential create \
>   --name "github-master" \
>   --identity-name "$ID_NAME" \
>   --resource-group "$RG" \
>   --issuer "https://token.actions.githubusercontent.com" \
>   --subject "repo:rodrivva/MediBot-API:ref:refs/heads/master" \
>   --audiences "api://AzureADTokenExchange"
>
> PRINCIPAL_ID=$(az identity show --name "$ID_NAME" --resource-group "$RG" --query principalId -o tsv)
> az role assignment create \
>   --assignee-object-id "$PRINCIPAL_ID" \
>   --assignee-principal-type ServicePrincipal \
>   --role Contributor \
>   --resource-group "$RG"
>
> echo "AZURE_CLIENT_ID:       $(az identity show --name "$ID_NAME" --resource-group "$RG" --query clientId -o tsv)"
> echo "AZURE_TENANT_ID:       $(az account show --query tenantId -o tsv)"
> echo "AZURE_SUBSCRIPTION_ID: $(az account show --query id -o tsv)"
> ```

---

## 2. Secretos en GitHub (`rodrivva/MediBot-API` → Settings → Secrets → Actions)

| Secreto | Valor |
| --- | --- |
| `DOCKERHUB_USERNAME` | Tu usuario de Docker Hub (`rodrivva`) |
| `DOCKERHUB_TOKEN` | Access Token de Docker Hub (Read & Write) |
| `AZURE_CLIENT_ID` | `clientId` de la Managed Identity `id-github-medibot` |
| `AZURE_TENANT_ID` | `tenantId` de tu suscripción Azure |
| `AZURE_SUBSCRIPTION_ID` | `id` de tu suscripción Azure |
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
