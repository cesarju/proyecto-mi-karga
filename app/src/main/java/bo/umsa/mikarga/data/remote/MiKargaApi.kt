package bo.umsa.mikarga.data.remote

import bo.umsa.mikarga.data.remote.dto.ActivoDto
import bo.umsa.mikarga.data.remote.dto.AdminUsersRequest
import bo.umsa.mikarga.data.remote.dto.AdminUsersResponse
import bo.umsa.mikarga.data.remote.dto.CargaAsignarRpc
import bo.umsa.mikarga.data.remote.dto.CargaDto
import bo.umsa.mikarga.data.remote.dto.CargaEstadoRpc
import bo.umsa.mikarga.data.remote.dto.DeviceTokenRequestDto
import bo.umsa.mikarga.data.remote.dto.EntregaSyncRequestDto
import bo.umsa.mikarga.data.remote.dto.EntregaSyncResultadoDto
import bo.umsa.mikarga.data.remote.dto.EstablecimientoDto
import bo.umsa.mikarga.data.remote.dto.EstablecimientoEscrituraDto
import bo.umsa.mikarga.data.remote.dto.HistorialEntregasDto
import bo.umsa.mikarga.data.remote.dto.IncidenciaSyncRequestDto
import bo.umsa.mikarga.data.remote.dto.OptimizarRutaRequestDto
import bo.umsa.mikarga.data.remote.dto.ParadaActualizacionDto
import bo.umsa.mikarga.data.remote.dto.ParadaEscrituraDto
import bo.umsa.mikarga.data.remote.dto.ParadaFilaDto
import bo.umsa.mikarga.data.remote.dto.PedidoActualizarRpc
import bo.umsa.mikarga.data.remote.dto.PedidoCrearRpc
import bo.umsa.mikarga.data.remote.dto.PedidoDto
import bo.umsa.mikarga.data.remote.dto.PosicionLoteDto
import bo.umsa.mikarga.data.remote.dto.PosicionSyncResultadoDto
import bo.umsa.mikarga.data.remote.dto.ProductoDto
import bo.umsa.mikarga.data.remote.dto.ProductoEscrituraDto
import bo.umsa.mikarga.data.remote.dto.RecalcularRutaRequestDto
import bo.umsa.mikarga.data.remote.dto.ResolveUsernameRequest
import bo.umsa.mikarga.data.remote.dto.ResolveUsernameResponse
import bo.umsa.mikarga.data.remote.dto.RutaActualizacionDto
import bo.umsa.mikarga.data.remote.dto.RutaEscrituraDto
import bo.umsa.mikarga.data.remote.dto.RutaFilaDto
import bo.umsa.mikarga.data.remote.dto.RutaRemoteDto
import bo.umsa.mikarga.data.remote.dto.StoreConfirmRequestDto
import bo.umsa.mikarga.data.remote.dto.SupervisionDto
import bo.umsa.mikarga.data.remote.dto.TiendaDto
import bo.umsa.mikarga.data.remote.dto.TiendaIdDto
import bo.umsa.mikarga.data.remote.dto.TrazadoRutaDto
import bo.umsa.mikarga.data.remote.dto.UsuarioDto
import bo.umsa.mikarga.data.remote.dto.VehiculoDto
import bo.umsa.mikarga.data.remote.dto.VehiculoEscrituraDto
import bo.umsa.mikarga.data.remote.dto.VehiculoEstadoRpc
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import okhttp3.RequestBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Headers
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

private const val USUARIOS_SELECT = "id,name,username,email,role,store_id,active"
private const val PRODUCTOS_SELECT = "id,external_id,name,category,unit,weight_kg,price_bs,active"
private const val ESTABLECIMIENTOS_SELECT = "id,external_id,name,type,address,lat,lng,active"
private const val VEHICULOS_SELECT = "id,external_id,plate,model,capacity_kg,status"
private const val PEDIDOS_SELECT =
    "id,external_id,store_id,status,created_at,approved_at,received_at," +
        "order_items(product_id,qty,products(external_id,name,weight_kg))"
private const val CARGAS_SELECT =
    "id,external_id,vehicle_id,driver_id,status,created_at," +
        "orders(external_id,id),load_events(status,detail,created_at)"
private const val RUTAS_SELECT =
    "id,external_id,load_id,status,version,total_km,created_at," +
        "loads(external_id,driver_id)," +
        "route_stops(id,store_id,seq,eta,status,stores(external_id,name,address,lat,lng))"
private const val RETORNAR_REPRESENTACION = "Prefer: return=representation"

/** Respuesta de health check de una Edge Function de Supabase. */
@Serializable
data class HealthDto(
    val status: String = "ok",
)

/**
 * Contrato Retrofit con Supabase (PostgREST y Edge Functions).
 * Se concentra en una sola interfaz para que Hilt inyecte un unico cliente.
 */
@Suppress("TooManyFunctions")
interface MiKargaApi {
    @GET("functions/v1/health")
    suspend fun health(): HealthDto

    /**
     * Perfil propio. El token se pasa explicitamente porque durante el login
     * todavia no esta persistido en la sesion.
     */
    @GET("rest/v1/users")
    suspend fun obtenerUsuario(
        @Header("Authorization") authorization: String,
        @Query("id") id: String,
        @Query("select") select: String,
    ): List<UsuarioDto>

    /**
     * Usuarios visibles segun RLS. Logistica necesita ver conductores para
     * asignar cargas, pero no tiene permiso sobre admin-users (solo admin).
     */
    @GET("rest/v1/users")
    suspend fun listarUsuarios(
        @Query("select") select: String = USUARIOS_SELECT,
        @Query("order") order: String = "name.asc",
    ): List<UsuarioDto>

    @GET("rest/v1/stores")
    suspend fun listarTiendas(
        @Query("select") select: String = "id,name",
        @Query("order") order: String = "name.asc",
    ): List<TiendaDto>

    @POST("functions/v1/resolve-username")
    suspend fun resolverUsuario(
        @Body request: ResolveUsernameRequest,
    ): ResolveUsernameResponse

    @POST("functions/v1/admin-users")
    suspend fun adminUsers(
        @Body request: AdminUsersRequest,
    ): AdminUsersResponse

    // --- Catalogos (PostgREST; RLS decide quién puede escribir) -------------
    @GET("rest/v1/products")
    suspend fun listarProductos(
        @Query("select") select: String = PRODUCTOS_SELECT,
        @Query("order") order: String = "name.asc",
    ): List<ProductoDto>

    @POST("rest/v1/products")
    @Headers(RETORNAR_REPRESENTACION)
    suspend fun crearProducto(
        @Body body: ProductoEscrituraDto,
    ): List<ProductoDto>

    @PATCH("rest/v1/products")
    @Headers(RETORNAR_REPRESENTACION)
    suspend fun actualizarProducto(
        @Query("external_id") filtro: String,
        @Body body: ProductoEscrituraDto,
    ): List<ProductoDto>

    @PATCH("rest/v1/products")
    @Headers(RETORNAR_REPRESENTACION)
    suspend fun activarProducto(
        @Query("external_id") filtro: String,
        @Body body: ActivoDto,
    ): List<ProductoDto>

    @GET("rest/v1/stores")
    suspend fun listarEstablecimientos(
        @Query("select") select: String = ESTABLECIMIENTOS_SELECT,
        @Query("order") order: String = "name.asc",
    ): List<EstablecimientoDto>

    @POST("rest/v1/stores")
    @Headers(RETORNAR_REPRESENTACION)
    suspend fun crearEstablecimiento(
        @Body body: EstablecimientoEscrituraDto,
    ): List<EstablecimientoDto>

    @PATCH("rest/v1/stores")
    @Headers(RETORNAR_REPRESENTACION)
    suspend fun actualizarEstablecimiento(
        @Query("external_id") filtro: String,
        @Body body: EstablecimientoEscrituraDto,
    ): List<EstablecimientoDto>

    @PATCH("rest/v1/stores")
    @Headers(RETORNAR_REPRESENTACION)
    suspend fun activarEstablecimiento(
        @Query("external_id") filtro: String,
        @Body body: ActivoDto,
    ): List<EstablecimientoDto>

    @GET("rest/v1/vehicles")
    suspend fun listarVehiculos(
        @Query("select") select: String = VEHICULOS_SELECT,
        @Query("order") order: String = "plate.asc",
    ): List<VehiculoDto>

    @POST("rest/v1/vehicles")
    @Headers(RETORNAR_REPRESENTACION)
    suspend fun crearVehiculo(
        @Body body: VehiculoEscrituraDto,
    ): List<VehiculoDto>

    @PATCH("rest/v1/vehicles")
    @Headers(RETORNAR_REPRESENTACION)
    suspend fun actualizarVehiculo(
        @Query("external_id") filtro: String,
        @Body body: VehiculoEscrituraDto,
    ): List<VehiculoDto>

    // --- Pedidos: lectura por PostgREST y escrituras por RPC ----------------
    @GET("rest/v1/orders")
    suspend fun listarPedidos(
        @Query("select") select: String = PEDIDOS_SELECT,
        @Query("order") order: String = "created_at.desc",
    ): List<PedidoDto>

    @GET("rest/v1/orders")
    suspend fun obtenerPedido(
        @Query("select") select: String = PEDIDOS_SELECT,
        @Query("external_id") filtro: String,
    ): List<PedidoDto>

    @GET("rest/v1/orders")
    suspend fun listarPedidosPorTienda(
        @Query("select") select: String = PEDIDOS_SELECT,
        @Query("store_id") filtro: String,
        @Query("order") order: String = "created_at.desc",
    ): List<PedidoDto>

    @POST("rest/v1/rpc/b2_order_create")
    suspend fun crearPedido(
        @Body body: PedidoCrearRpc,
    ): PedidoDto

    @POST("rest/v1/rpc/b2_order_update")
    suspend fun actualizarPedido(
        @Body body: PedidoActualizarRpc,
    ): PedidoDto

    // --- Cargas: lectura por PostgREST y escrituras por RPC -----------------
    @GET("rest/v1/loads")
    suspend fun listarCargas(
        @Query("select") select: String = CARGAS_SELECT,
        @Query("order") order: String = "created_at.desc",
    ): List<CargaDto>

    @GET("rest/v1/loads")
    suspend fun obtenerCarga(
        @Query("select") select: String = CARGAS_SELECT,
        @Query("external_id") filtro: String,
    ): List<CargaDto>

    @POST("rest/v1/rpc/b2_load_assign")
    suspend fun asignarCarga(
        @Body body: CargaAsignarRpc,
    ): CargaDto

    @POST("rest/v1/rpc/b2_load_status")
    suspend fun cambiarEstadoCarga(
        @Body body: CargaEstadoRpc,
    ): CargaDto

    @POST("rest/v1/rpc/b2_vehicle_status")
    suspend fun cambiarEstadoVehiculo(
        @Body body: VehiculoEstadoRpc,
    ): VehiculoDto

    // --- Rutas persistidas: lectura por RLS y escritura de logistica --------
    @GET("rest/v1/routes")
    suspend fun listarRutas(
        @Query("select") select: String = RUTAS_SELECT,
        @Query("external_id") externalId: String? = null,
        @Query("id") id: String? = null,
        @Query("order") order: String = "created_at.desc",
    ): List<RutaFilaDto>

    @POST("rest/v1/routes")
    @Headers(RETORNAR_REPRESENTACION)
    suspend fun crearRuta(
        @Body body: RutaEscrituraDto,
    ): List<RutaFilaDto>

    @PATCH("rest/v1/routes")
    @Headers(RETORNAR_REPRESENTACION)
    suspend fun actualizarRuta(
        @Query("id") filtro: String,
        @Body body: RutaActualizacionDto,
    ): List<RutaFilaDto>

    @GET("rest/v1/stores")
    suspend fun listarTiendasIdentificadores(
        @Query("select") select: String = "id,external_id",
    ): List<TiendaIdDto>

    @POST("rest/v1/route_stops")
    @Headers(RETORNAR_REPRESENTACION)
    suspend fun crearParada(
        @Body body: ParadaEscrituraDto,
    ): List<ParadaFilaDto>

    @PATCH("rest/v1/route_stops")
    @Headers(RETORNAR_REPRESENTACION)
    suspend fun actualizarParada(
        @Query("id") filtro: String,
        @Body body: ParadaActualizacionDto,
    ): List<ParadaFilaDto>

    // --- FASE B3: sincronizacion de posiciones y motor de rutas -------------
    @POST("functions/v1/positions")
    suspend fun sincronizarPosiciones(
        @Body lote: PosicionLoteDto,
    ): Response<PosicionSyncResultadoDto>

    @POST("functions/v1/routes/optimize")
    suspend fun optimizarRuta(
        @Body solicitud: OptimizarRutaRequestDto,
    ): RutaRemoteDto

    @POST("functions/v1/routes/recalculate")
    suspend fun recalcularRutaRemota(
        @Body solicitud: RecalcularRutaRequestDto,
    ): RutaRemoteDto

    @GET("functions/v1/routes/alternatives")
    suspend fun alternativasRuta(
        @Query("route_id") routeId: String,
    ): RutaRemoteDto

    @GET("functions/v1/routes/geometry")
    suspend fun trazadoRuta(
        @Query("route_id") routeId: String,
    ): TrazadoRutaDto

    // --- FASE B4: entregas offline-first, evidencias y push -----------------
    @POST("functions/v1/deliveries/sync")
    suspend fun sincronizarEntrega(
        @Body entrega: EntregaSyncRequestDto,
    ): EntregaSyncResultadoDto

    @POST("functions/v1/deliveries/incidents")
    suspend fun registrarIncidencia(
        @Body incidencia: IncidenciaSyncRequestDto,
    ): Response<JsonObject>

    @POST("functions/v1/deliveries/store-confirm")
    suspend fun confirmarRecepcion(
        @Body confirmacion: StoreConfirmRequestDto,
    ): Response<JsonObject>

    @GET("functions/v1/deliveries/history")
    suspend fun historialEntregas(
        @Query("load_id") loadId: String? = null,
    ): HistorialEntregasDto

    @GET("functions/v1/deliveries/supervision")
    suspend fun supervision(): SupervisionDto

    @POST("functions/v1/deliveries/device-token")
    suspend fun deviceToken(
        @Body token: DeviceTokenRequestDto,
    ): Response<JsonObject>

    /** Subida directa al bucket privado; la RLS exige carpeta del propio uid. */
    @PUT("storage/v1/object/evidences/{ruta}")
    suspend fun subirEvidencia(
        @Path("ruta", encoded = true) ruta: String,
        @Body bytes: RequestBody,
    ): Response<JsonObject>
}
