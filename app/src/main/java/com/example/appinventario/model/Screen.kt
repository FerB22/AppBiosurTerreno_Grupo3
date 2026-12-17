package com.example.appinventario.model

sealed class Screen(val route: String) {
    data object Login : Screen("login")
    data object RegistroUsuario : Screen("registro_usuario")
    data object RecuperarPassword : Screen("recuperar_password")
    data object Home : Screen("home")
    data object Registro : Screen("registro")
    data object Detalle : Screen("detalle/{servicioId}") {
        fun createRoute(servicioId: Long): String = "detalle/$servicioId"
    }
    data object Configuracion : Screen("configuracion")
    data object Perfil : Screen("perfil")
}