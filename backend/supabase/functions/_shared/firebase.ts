/**
 * Verificacion de Firebase ID tokens.
 *
 * Firebase firma los ID tokens con RS256. Las claves publicas se publican como
 * JWKS en Google; `jose` las descarga y cachea automaticamente. Se valida
 * ademas emisor, audiencia y expiracion.
 */

import { createRemoteJWKSet, jwtVerify } from "npm:jose@5";
import type { TokenVerifier } from "./auth.ts";

const FIREBASE_JWKS = new URL(
    "https://www.googleapis.com/service_accounts/v1/jwk/securetoken@system.gserviceaccount.com",
);

/** Crea un verificador para el proyecto Firebase indicado. */
export function createFirebaseTokenVerifier(projectId: string): TokenVerifier {
    const normalizedProjectId = projectId.trim();
    if (normalizedProjectId.length === 0) {
        return () => Promise.resolve(null);
    }

    const jwks = createRemoteJWKSet(FIREBASE_JWKS);
    return async (token: string) => {
        try {
            const { payload } = await jwtVerify(token, jwks, {
                issuer: `https://securetoken.google.com/${normalizedProjectId}`,
                audience: normalizedProjectId,
            });
            const uid = typeof payload.sub === "string" ? payload.sub : null;
            if (uid === null || uid.length === 0) {
                return null;
            }
            const email = typeof payload.email === "string" ? payload.email : null;
            return { uid, email };
        } catch {
            return null;
        }
    };
}
