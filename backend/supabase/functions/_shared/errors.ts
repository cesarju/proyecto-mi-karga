/** Error de servicio con codigo estable para mapear a respuestas HTTP. */
export class ServiceError extends Error {
    constructor(
        readonly code: string,
        message: string,
        readonly status: number,
    ) {
        super(message);
        this.name = "ServiceError";
    }
}
