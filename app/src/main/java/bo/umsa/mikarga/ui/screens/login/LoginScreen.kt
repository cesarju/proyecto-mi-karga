package bo.umsa.mikarga.ui.screens.login

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import bo.umsa.mikarga.BuildConfig
import bo.umsa.mikarga.ui.theme.MiKargaTheme

/** Pantalla de inicio de sesion con correo o nombre de usuario. */
@Composable
fun LoginScreen(
    alRecuperarContrasena: () -> Unit,
    viewModel: LoginViewModel = hiltViewModel(),
) {
    val estado by viewModel.estado.collectAsStateWithLifecycle()
    LoginContent(
        estado = estado,
        alCambiarIdentificador = viewModel::cambiarIdentificador,
        alCambiarContrasena = viewModel::cambiarContrasena,
        alAlternarContrasena = viewModel::alternarContrasenaVisible,
        alIngresar = viewModel::ingresar,
        alRecuperarContrasena = alRecuperarContrasena,
    )
}

@Composable
private fun LoginContent(
    estado: LoginUiState,
    alCambiarIdentificador: (String) -> Unit,
    alCambiarContrasena: (String) -> Unit,
    alAlternarContrasena: () -> Unit,
    alIngresar: () -> Unit,
    alRecuperarContrasena: () -> Unit,
) {
    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 28.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = "MiKarga",
            style = MaterialTheme.typography.displaySmall,
            color = MaterialTheme.colorScheme.primary,
        )
        Text(
            text = "Logistica de distribucion",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp, bottom = 32.dp),
        )

        Text(
            text = "Inicia sesion",
            style = MaterialTheme.typography.headlineSmall,
        )
        Text(
            text = "Accede con tu correo o nombre de usuario.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 4.dp, bottom = 20.dp),
        )

        if (BuildConfig.FLAVOR == "demo") {
            Text(
                text = "Demo: admin, logistica, jquispe o tienda_sopocachi. Cualquier contrasena no vacia.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
            )
        }

        OutlinedTextField(
            value = estado.identificador,
            onValueChange = alCambiarIdentificador,
            label = { Text("Correo o nombre de usuario") },
            leadingIcon = { Icon(Icons.Outlined.Person, contentDescription = null) },
            singleLine = true,
            enabled = !estado.cargando,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
            modifier = Modifier.fillMaxWidth(),
        )

        OutlinedTextField(
            value = estado.contrasena,
            onValueChange = alCambiarContrasena,
            label = { Text("Contrasena") },
            leadingIcon = { Icon(Icons.Outlined.Lock, contentDescription = null) },
            trailingIcon = {
                IconButton(onClick = alAlternarContrasena) {
                    Icon(
                        imageVector = if (estado.contrasenaVisible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                        contentDescription = if (estado.contrasenaVisible) "Ocultar contrasena" else "Mostrar contrasena",
                    )
                }
            },
            singleLine = true,
            enabled = !estado.cargando,
            visualTransformation =
                if (estado.contrasenaVisible) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { alIngresar() }),
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
        )

        if (estado.error != null) {
            Text(
                text = estado.error,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
            )
        }

        Spacer(modifier = Modifier.height(20.dp))

        Button(
            onClick = alIngresar,
            enabled = !estado.cargando,
            modifier = Modifier.fillMaxWidth().height(52.dp),
        ) {
            if (estado.cargando) {
                CircularProgressIndicator(
                    modifier = Modifier.height(20.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onPrimary,
                )
                Text(text = "Ingresando...", modifier = Modifier.padding(start = 12.dp))
            } else {
                Text(text = "Ingresar")
            }
        }

        TextButton(
            onClick = alRecuperarContrasena,
            enabled = !estado.cargando,
            modifier = Modifier.padding(top = 8.dp),
        ) {
            Text(text = "Olvidaste tu contrasena?")
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun LoginContentPreview() {
    MiKargaTheme {
        LoginContent(
            estado = LoginUiState(identificador = "jquispe"),
            alCambiarIdentificador = {},
            alCambiarContrasena = {},
            alAlternarContrasena = {},
            alIngresar = {},
            alRecuperarContrasena = {},
        )
    }
}
