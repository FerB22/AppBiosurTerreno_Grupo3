package com.example.appinventario.util

import com.example.appinventario.model.RolUsuario

/**
 * Resultado de la validación de credenciales bajo la política de denegación por defecto.
 */
sealed class ValidacionCredencialesResult {
    data class Exitoso(val emailSanitizado: String, val rol: RolUsuario) : ValidacionCredencialesResult()
    data class Denegado(val mensaje: String) : ValidacionCredencialesResult()
}

/**
 * Validador de seguridad que aplica estrictamente el principio de denegación por defecto (Default Deny)
 * y asignación por menor privilegio (Least Privilege).
 */
object AuthSecurityValidator {

    // Lista blanca estricta e inmutable de dominios corporativos autorizados (4 roles)
    val DOMINIOS_PERMITIDOS: Set<String> = setOf(
        "operario.biosur.cl",
        "biosur.cl",
        "operaciones.biosur.cl",
        "administracion.biosur.cl"
    )

    private val REGEX_PARTE_LOCAL = Regex("^[a-zA-Z0-9._%+-]+$")
    private val REGEX_TELEFONO = Regex("^[+0-9\\s()-]{7,20}$")

    fun validarEmail(emailRaw: String): ValidacionCredencialesResult {
        if (emailRaw.isBlank()) {
            return ValidacionCredencialesResult.Denegado("El correo institucional no puede estar en blanco.")
        }

        val emailLimpio = emailRaw.trim().lowercase()

        if (emailLimpio.contains(" ")) {
            return ValidacionCredencialesResult.Denegado("El correo no puede contener espacios en blanco.")
        }

        val partes = emailLimpio.split("@")
        if (partes.size != 2) {
            return ValidacionCredencialesResult.Denegado("Estructura de correo no válida. Debe contener exactamente un signo '@'.")
        }

        val parteLocal = partes[0]
        val dominio = partes[1]

        if (parteLocal.isBlank() || !REGEX_PARTE_LOCAL.matches(parteLocal)) {
            return ValidacionCredencialesResult.Denegado("El nombre de usuario contiene caracteres no permitidos antes de la '@'.")
        }

        if (dominio !in DOMINIOS_PERMITIDOS) {
            return ValidacionCredencialesResult.Denegado(
                "Acceso denegado por defecto: el dominio institucional '@$dominio' no está autorizado. Ingrese una cuenta @biosur.cl o @administracion.biosur.cl."
            )
        }

        val rolAsignado = when (dominio) {
            "operario.biosur.cl" -> RolUsuario.OPERARIO_TERRENO
            "biosur.cl" -> RolUsuario.SUPERVISOR_TERRENO
            "operaciones.biosur.cl" -> RolUsuario.JEFE_OPERACIONES
            "administracion.biosur.cl" -> RolUsuario.ADMINISTRADOR
            else -> return ValidacionCredencialesResult.Denegado("Dominio no mapeado a ningún privilegio operativo.")
        }

        return ValidacionCredencialesResult.Exitoso(emailLimpio, rolAsignado)
    }

    fun validarPassword(password: String): String? {
        if (password.isBlank()) {
            return "La contraseña no puede estar en blanco."
        }
        if (password.length < 6) {
            return "La contraseña debe tener al menos 6 caracteres."
        }
        return null
    }

    /** Política estricta usada en registro y restablecimiento de contraseña (alineada con ms-usuarios). */
    fun validarPasswordSegura(password: String): String? {
        if (password.isBlank()) {
            return "La contraseña es obligatoria."
        }
        if (password.length < 8) {
            return "Debe tener al menos 8 caracteres."
        }
        val tieneMayuscula = password.any { it.isUpperCase() }
        val tieneMinuscula = password.any { it.isLowerCase() }
        val tieneDigito = password.any { it.isDigit() }
        if (!tieneMayuscula || !tieneMinuscula || !tieneDigito) {
            return "Debe incluir al menos una mayúscula, una minúscula y un número."
        }
        return null
    }

    fun validarConfirmacionPassword(password: String, confirmacion: String): String? {
        if (confirmacion.isBlank()) {
            return "Debe confirmar la contraseña."
        }
        if (password != confirmacion) {
            return "Las contraseñas no coinciden."
        }
        return null
    }

    fun validarNombreCompleto(nombre: String): String? {
        val limpio = nombre.trim()
        if (limpio.isBlank()) {
            return "El nombre completo es obligatorio."
        }
        if (limpio.length < 3) {
            return "El nombre debe tener al menos 3 caracteres."
        }
        if (limpio.length > 100) {
            return "El nombre no puede superar los 100 caracteres."
        }
        return null
    }

    fun validarTelefonoOpcional(telefono: String): String? {
        val limpio = telefono.trim()
        if (limpio.isBlank()) return null
        if (!REGEX_TELEFONO.matches(limpio)) {
            return "Formato de teléfono inválido (ej: +56 9 8123 4567)."
        }
        return null
    }

    fun validarRolParaDominio(rolSolicitado: RolUsuario, rolPorDominio: RolUsuario): String? {
        if (rolSolicitado.nivelPrivilegio > rolPorDominio.nivelPrivilegio) {
            return "El rol ${rolSolicitado.titulo} requiere un correo @${rolSolicitado.dominioAutorizado}."
        }
        return null
    }

    fun inferirNombreDesdeEmail(email: String): String {
        val parteLocal = email.trim().substringBefore("@")
        if (parteLocal.isBlank()) return "Usuario Biosur"

        return parteLocal
            .split(".", "_", "-")
            .filter { it.isNotBlank() }
            .joinToString(" ") { palabra ->
                palabra.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
            }
    }
}