package bo.umsa.mikarga.ui.screens.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Route
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material.icons.outlined.Work
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import bo.umsa.mikarga.R
import bo.umsa.mikarga.domain.model.Carga
import bo.umsa.mikarga.domain.model.EstadoCarga
import bo.umsa.mikarga.domain.model.EstadoPedido
import bo.umsa.mikarga.domain.model.ItemPedido
import bo.umsa.mikarga.domain.model.Pedido
import bo.umsa.mikarga.domain.model.ResumenInicio
import bo.umsa.mikarga.domain.model.Rol
import bo.umsa.mikarga.domain.model.SeccionMenu
import bo.umsa.mikarga.domain.model.Usuario
import bo.umsa.mikarga.ui.common.EstadoCargaChip
import bo.umsa.mikarga.ui.common.EstadoPedidoChip
import bo.umsa.mikarga.ui.common.etiqueta
import bo.umsa.mikarga.ui.common.formatearFecha
import bo.umsa.mikarga.ui.components.BotonPrincipal
import bo.umsa.mikarga.ui.components.EncabezadoSaludo
import bo.umsa.mikarga.ui.components.TarjetaMiKarga
import bo.umsa.mikarga.ui.components.TarjetaResumen
import bo.umsa.mikarga.ui.screens.common.EstadoVacio
import bo.umsa.mikarga.ui.theme.Dimens
import bo.umsa.mikarga.ui.theme.MiKargaTheme

/** Inicio por rol: saludo y resumen con cargando, error con reintentar, vacio y contenido. */
@Composable
fun InicioPanel(
    usuario: Usuario,
    estado: InicioUiState,
    alReintentar: () -> Unit,
    alAbrirSeccion: (SeccionMenu) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier =
            modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(Dimens.M),
        verticalArrangement = Arrangement.spacedBy(Dimens.M),
    ) {
        EncabezadoSaludo(nombre = usuario.nombre, subtitulo = usuario.rol.etiqueta())
        val resumen = estado.resumen
        when {
            estado.cargando -> Cargando()
            estado.error != null -> ErrorInicio(estado.error, alReintentar)
            resumen is ResumenInicio.Conductor -> PanelConductor(resumen, alAbrirSeccion)
            resumen is ResumenInicio.Operacion -> PanelOperacion(resumen, alAbrirSeccion)
            resumen is ResumenInicio.Tienda -> PanelTienda(resumen, alAbrirSeccion)
        }
    }
}

@Composable
private fun Cargando() {
    val descripcion = stringResource(R.string.inicio_cargando)
    Box(
        contentAlignment = Alignment.Center,
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(vertical = Dimens.Xl)
                .semantics { contentDescription = descripcion },
    ) {
        CircularProgressIndicator()
    }
}

@Composable
private fun ErrorInicio(
    detalle: String,
    alReintentar: () -> Unit,
) {
    EstadoVacio(
        titulo = stringResource(R.string.inicio_error_titulo),
        descripcion = detalle.ifBlank { stringResource(R.string.inicio_error_detalle) },
        icono = Icons.Outlined.ErrorOutline,
        textoAccion = stringResource(R.string.inicio_reintentar),
        alAccion = alReintentar,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun PanelConductor(
    resumen: ResumenInicio.Conductor,
    alAbrirSeccion: (SeccionMenu) -> Unit,
) {
    val carga = resumen.carga
    if (carga == null) {
        EstadoVacio(
            titulo = stringResource(R.string.inicio_carga_vacia_titulo),
            descripcion = stringResource(R.string.inicio_carga_vacia_detalle),
            icono = Icons.Outlined.LocalShipping,
            modifier = Modifier.fillMaxWidth(),
        )
        return
    }
    TarjetaMiKarga(modifier = Modifier.fillMaxWidth(), alPulsar = { alAbrirSeccion(SeccionMenu.MI_CARGA) }) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.S),
        ) {
            Text(
                text = stringResource(R.string.inicio_carga_titulo),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f),
            )
            EstadoCargaChip(carga.estado)
        }
        if (resumen.paradasTotal > 0) {
            Text(
                text = stringResource(R.string.inicio_paradas_avance, resumen.paradasEntregadas, resumen.paradasTotal),
                style = MaterialTheme.typography.bodyMedium,
            )
            LinearProgressIndicator(progress = { resumen.progreso }, modifier = Modifier.fillMaxWidth())
        }
        resumen.siguienteParada?.let {
            Text(
                text = stringResource(R.string.inicio_siguiente_parada, it),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    val textoBoton =
        if (resumen.paradasEntregadas > 0) R.string.inicio_continuar_recorrido else R.string.inicio_iniciar_recorrido
    BotonPrincipal(
        texto = stringResource(textoBoton),
        icono = Icons.Outlined.Route,
        alPulsar = { alAbrirSeccion(SeccionMenu.MI_RUTA) },
    )
    TextButton(
        onClick = { alAbrirSeccion(SeccionMenu.MI_CARGA) },
        modifier = Modifier.fillMaxWidth().heightIn(min = Dimens.AreaTactil),
    ) {
        Text(stringResource(R.string.inicio_ver_mi_carga))
    }
}

@Composable
private fun PanelOperacion(
    resumen: ResumenInicio.Operacion,
    alAbrirSeccion: (SeccionMenu) -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(Dimens.M)) {
        TarjetaResumen(
            valor = resumen.pedidosPorAprobar.toString(),
            etiqueta = stringResource(R.string.inicio_pedidos_por_aprobar),
            icono = Icons.Outlined.ReceiptLong,
            alPulsar = { alAbrirSeccion(SeccionMenu.PEDIDOS) },
            modifier = Modifier.weight(1f),
        )
        TarjetaResumen(
            valor = resumen.cargasActivas.toString(),
            etiqueta = stringResource(R.string.inicio_cargas_activas),
            icono = Icons.Outlined.Work,
            alPulsar = { alAbrirSeccion(SeccionMenu.CARGAS) },
            modifier = Modifier.weight(1f),
        )
    }
    TarjetaResumen(
        valor = resumen.rutasEnCurso.toString(),
        etiqueta = stringResource(R.string.inicio_rutas_en_curso),
        icono = Icons.Outlined.Route,
        alPulsar = { alAbrirSeccion(SeccionMenu.SUPERVISION) },
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun PanelTienda(
    resumen: ResumenInicio.Tienda,
    alAbrirSeccion: (SeccionMenu) -> Unit,
) {
    val ultimo = resumen.ultimoPedido
    if (ultimo == null) {
        EstadoVacio(
            titulo = stringResource(R.string.inicio_sin_pedidos_titulo),
            descripcion = stringResource(R.string.inicio_sin_pedidos_detalle),
            icono = Icons.Outlined.Inventory2,
            modifier = Modifier.fillMaxWidth(),
        )
    } else {
        TarjetaMiKarga(modifier = Modifier.fillMaxWidth(), alPulsar = { alAbrirSeccion(SeccionMenu.MIS_PEDIDOS) }) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Dimens.S),
            ) {
                Text(
                    text = stringResource(R.string.inicio_ultimo_pedido),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
                EstadoPedidoChip(ultimo.estado)
            }
            Text(
                text = stringResource(R.string.inicio_pedido_detalle, ultimo.items.size, ultimo.creadoEnEpochSegundos.formatearFecha()),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(Dimens.M)) {
            TarjetaResumen(
                valor = resumen.pedidosEnCurso.toString(),
                etiqueta = stringResource(R.string.inicio_pedidos_en_curso),
                icono = Icons.Outlined.ReceiptLong,
                alPulsar = { alAbrirSeccion(SeccionMenu.MIS_PEDIDOS) },
                modifier = Modifier.weight(1f),
            )
            TarjetaResumen(
                valor = resumen.porConfirmar.toString(),
                etiqueta = stringResource(R.string.inicio_por_confirmar),
                icono = Icons.Outlined.TaskAlt,
                alPulsar = { alAbrirSeccion(SeccionMenu.MIS_ENTREGAS) },
                modifier = Modifier.weight(1f),
            )
        }
    }
    BotonPrincipal(
        texto = stringResource(R.string.inicio_hacer_pedido),
        icono = Icons.Outlined.Inventory2,
        alPulsar = { alAbrirSeccion(SeccionMenu.MIS_PEDIDOS) },
    )
}

private fun usuarioDemo(rol: Rol) = Usuario("u1", "Carlos Mamani", "carlos", "carlos@mikarga.bo", rol)

@Preview(showBackground = true)
@Composable
private fun InicioConductorPreview() {
    MiKargaTheme {
        InicioPanel(
            usuario = usuarioDemo(Rol.DRIVER),
            estado =
                InicioUiState(
                    cargando = false,
                    resumen =
                        ResumenInicio.Conductor(
                            carga = Carga("c1", listOf("p1"), "v1", "u1", EstadoCarga.IN_TRANSIT, 0),
                            paradasTotal = 8,
                            paradasEntregadas = 3,
                            siguienteParada = "Tienda Los Andes",
                        ),
                ),
            alReintentar = {},
            alAbrirSeccion = {},
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun InicioTiendaPreview() {
    MiKargaTheme {
        InicioPanel(
            usuario = usuarioDemo(Rol.STORE),
            estado =
                InicioUiState(
                    cargando = false,
                    resumen =
                        ResumenInicio.Tienda(
                            ultimoPedido =
                                Pedido("p1", "s1", listOf(ItemPedido("x", "Leche", 10, 1.0)), EstadoPedido.APROBADO, 0),
                            pedidosEnCurso = 2,
                            porConfirmar = 1,
                        ),
                ),
            alReintentar = {},
            alAbrirSeccion = {},
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun InicioErrorPreview() {
    MiKargaTheme {
        InicioPanel(
            usuario = usuarioDemo(Rol.ADMIN),
            estado = InicioUiState(cargando = false, error = ""),
            alReintentar = {},
            alAbrirSeccion = {},
        )
    }
}
