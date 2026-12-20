# Experiential gateway integration

JARVIS can optionally send OpenAI-compatible chat-completion requests through a separately
installed Experiential gateway. This adapter does not install or launch Experiential itself.

## Enable it

1. Install and configure Experiential using its upstream instructions:
   https://github.com/experientiallabs/experiential
2. Start the gateway on a trusted local interface. Confirm the actual listen address and port
   from the gateway output; do not assume the example port below is correct.
3. Set these variables in the private JARVIS backend environment:

   ```dotenv
   JARVIS_EXPERIENTIAL_GATEWAY_ENABLED=true
   JARVIS_EXPERIENTIAL_GATEWAY_BASE_URL=http://127.0.0.1:8765/v1
   JARVIS_EXPERIENTIAL_GATEWAY_MODEL_ID=your-configured-gateway-alias
   JARVIS_EXPERIENTIAL_GATEWAY_API_KEY=your-gateway-key
   ```

4. Restart the JARVIS backend.

The gateway is disabled by default. JARVIS classifies it as a cloud-capable route, even when
the gateway process is on localhost, because the gateway may forward prompts to remote
providers. Requests with `privacy_mode=local_only` never use it. Requests must explicitly
set `privacy_mode=allow_cloud` to make it eligible. When a local model is configured, that
local model remains first and the gateway is a fallback.

The adapter uses the OpenAI-compatible `/chat/completions` endpoint. It does not add
Experiential's Python package or native gateway dependencies to the JARVIS backend, and it
does not configure upstream telemetry, create provider credentials, start services, or incur
provider spend. Experiential documents anonymous aggregate product telemetry as enabled by
default; review its upstream telemetry settings separately before enabling the gateway.

## Scope

This is the first integration slice: configuration and model routing. Usage metering,
identity-specific budgets, trace evaluation, and the Experiential coding agent are not
implemented by this adapter yet.
