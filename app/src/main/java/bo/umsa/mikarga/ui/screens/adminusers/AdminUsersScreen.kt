package bo.umsa.mikarga.ui.screens.adminusers

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import bo.umsa.mikarga.domain.model.Rol
import bo.umsa.mikarga.domain.model.Tienda
import bo.umsa.mikarga.domain.model.Usuario
import bo.umsa.mikarga.ui.common.etiqueta

/**
 * Administracion de usuarios (solo admin): lista, crea, edita y activa o
 * desactiva cuentas. La validacion final ocurre en la Edge Function.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminUsersScreen(
    uidActual: String,
    alVolver: () -> Unit,
    viewModel: AdminUsersViewModel = hiltViewModel(),
) {
    val estado by viewModel.estado.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(estado.mensaje) {
        val mensaje = estado.mensaje ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(mensaje)
        viewModel.consumirMensaje()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Usuarios") },
                navigationIcon = {
                    IconButton(onClick = alVolver) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Volver")
                    }
                },
                actions = {
                    IconButton(onClick = viewModel::cargar, enabled = !estado.cargando) {
                        Icon(Icons.Outlined.Refresh, contentDescription = "Actualizar")
                    }
                },
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = viewModel::abrirCrear,
                icon = { Icon(Icons.Outlined.Add, contentDescription = null) },
                text = { Text("Nuevo usuario") },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        ContenidoUsuarios(
            estado = estado,
            uidActual = uidActual,
            alReintentar = viewModel::cargar,
            alEditar = viewModel::abrirEditar,
            alCambiarEstado = viewModel::alternarActivo,
            modifier = Modifier.padding(padding),
        )
    }

    estado.formulario?.let { formulario ->
        FormularioDialog(
            formulario = formulario,
            tiendas = estado.tiendas,
            guardando = estado.guardando,
            error = estado.errorFormulario,
            viewModel = viewModel,
        )
    }
}

@Composable
private fun ContenidoUsuarios(
    estado: AdminUsersUiState,
    uidActual: String,
    alReintentar: () -> Unit,
    alEditar: (Usuario) -> Unit,
    alCambiarEstado: (Usuario, Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    when {
        estado.cargando && estado.usuarios.isEmpty() -> {
            Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }

        estado.error != null && estado.usuarios.isEmpty() -> {
            Column(
                modifier = modifier.fillMaxSize().padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = "No se pudieron cargar los usuarios.",
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    text = estado.error,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 8.dp),
                )
                Button(onClick = alReintentar, modifier = Modifier.padding(top = 16.dp)) {
                    Text("Reintentar")
                }
            }
        }

        estado.usuarios.isEmpty() -> {
            Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("No hay usuarios registrados.")
            }
        }

        else -> {
            LazyColumn(
                modifier = modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(estado.usuarios, key = { it.id }) { usuario ->
                    UsuarioCard(
                        usuario = usuario,
                        esUsuarioActual = usuario.id == uidActual,
                        alEditar = { alEditar(usuario) },
                        alCambiarEstado = { activo -> alCambiarEstado(usuario, activo) },
                    )
                }
            }
        }
    }
}

@Composable
private fun UsuarioCard(
    usuario: Usuario,
    esUsuarioActual: Boolean,
    alEditar: () -> Unit,
    alCambiarEstado: (Boolean) -> Unit,
) {
    Card(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(onClick = alEditar),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = usuario.nombre,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "@${usuario.username}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = usuario.email,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier.padding(top = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Etiqueta(
                        texto = usuario.rol.etiqueta(),
                        contenedor = MaterialTheme.colorScheme.primaryContainer,
                        contenido = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    if (!usuario.activo) {
                        Etiqueta(
                            texto = "Inactivo",
                            contenedor = MaterialTheme.colorScheme.errorContainer,
                            contenido = MaterialTheme.colorScheme.onErrorContainer,
                        )
                    }
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Switch(
                    checked = usuario.activo,
                    onCheckedChange = alCambiarEstado,
                    enabled = !esUsuarioActual,
                )
                Text(
                    text = if (usuario.activo) "Activo" else "Inactivo",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun Etiqueta(
    texto: String,
    contenedor: Color,
    contenido: Color,
) {
    Surface(
        color = contenedor,
        contentColor = contenido,
        shape = RoundedCornerShape(50),
    ) {
        Text(
            text = texto,
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
        )
    }
}

@Composable
private fun FormularioDialog(
    formulario: FormularioUsuario,
    tiendas: List<Tienda>,
    guardando: Boolean,
    error: String?,
    viewModel: AdminUsersViewModel,
) {
    AlertDialog(
        onDismissRequest = { if (!guardando) viewModel.cerrarFormulario() },
        title = { Text(if (formulario.esEdicion) "Editar usuario" else "Nuevo usuario") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedTextField(
                    value = formulario.nombre,
                    onValueChange = viewModel::cambiarNombre,
                    label = { Text("Nombre completo") },
                    singleLine = true,
                    enabled = !guardando,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = formulario.username,
                    onValueChange = viewModel::cambiarUsername,
                    label = { Text("Nombre de usuario") },
                    singleLine = true,
                    enabled = !guardando,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = formulario.email,
                    onValueChange = viewModel::cambiarEmail,
                    label = { Text("Correo electronico") },
                    singleLine = true,
                    enabled = !guardando,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (!formulario.esEdicion) {
                    OutlinedTextField(
                        value = formulario.contrasena,
                        onValueChange = viewModel::cambiarContrasena,
                        label = { Text("Contrasena inicial") },
                        singleLine = true,
                        enabled = !guardando,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        supportingText = { Text("Minimo 8 caracteres") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                SelectorRol(
                    rol = formulario.rol,
                    habilitado = !guardando,
                    alCambiar = viewModel::cambiarRol,
                )

                if (formulario.rol == Rol.STORE) {
                    SelectorTienda(
                        tiendas = tiendas,
                        storeId = formulario.storeId,
                        habilitado = !guardando,
                        alCambiar = viewModel::cambiarTienda,
                    )
                }

                if (error != null) {
                    Text(
                        text = error,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = viewModel::guardar, enabled = !guardando) {
                if (guardando) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                } else {
                    Text("Guardar")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = viewModel::cerrarFormulario, enabled = !guardando) {
                Text("Cancelar")
            }
        },
    )
}

@Composable
private fun SelectorRol(
    rol: Rol,
    habilitado: Boolean,
    alCambiar: (Rol) -> Unit,
) {
    var expandido by remember { mutableStateOf(false) }
    Column {
        Text(
            text = "Rol",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Box {
            OutlinedButton(
                onClick = { expandido = true },
                enabled = habilitado,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = rol.etiqueta(),
                    textAlign = TextAlign.Start,
                    modifier = Modifier.weight(1f),
                )
                Icon(Icons.Outlined.ArrowDropDown, contentDescription = null)
            }
            DropdownMenu(expanded = expandido, onDismissRequest = { expandido = false }) {
                Rol.entries.forEach { opcion ->
                    DropdownMenuItem(
                        text = { Text(opcion.etiqueta()) },
                        onClick = {
                            expandido = false
                            alCambiar(opcion)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun SelectorTienda(
    tiendas: List<Tienda>,
    storeId: String?,
    habilitado: Boolean,
    alCambiar: (String?) -> Unit,
) {
    var expandido by remember { mutableStateOf(false) }
    val seleccionada = tiendas.firstOrNull { it.id == storeId }
    Column {
        Text(
            text = "Tienda",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Box {
            OutlinedButton(
                onClick = { expandido = true },
                enabled = habilitado && tiendas.isNotEmpty(),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = seleccionada?.nombre ?: "Selecciona una tienda",
                    textAlign = TextAlign.Start,
                    modifier = Modifier.weight(1f),
                )
                Icon(Icons.Outlined.ArrowDropDown, contentDescription = null)
            }
            DropdownMenu(expanded = expandido, onDismissRequest = { expandido = false }) {
                tiendas.forEach { tienda ->
                    DropdownMenuItem(
                        text = { Text(tienda.nombre) },
                        onClick = {
                            expandido = false
                            alCambiar(tienda.id)
                        },
                    )
                }
            }
        }
        if (tiendas.isEmpty()) {
            Text(
                text = "No hay tiendas disponibles.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}
