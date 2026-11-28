/** Edge Function `health`: senal de vida para el dashboard y el balanceador. */

import { createHealthHandler } from "./handler.ts";

const handler = createHealthHandler({ now: () => new Date() });

Deno.serve(handler);
