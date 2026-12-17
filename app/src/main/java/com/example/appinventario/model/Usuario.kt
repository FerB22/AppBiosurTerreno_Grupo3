package com.example.appinventario.model

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Roles de usuario dentro del sistema según el principio de menor privilegio (Least Privilege).
 * Cada uno de los 4 roles otorga capacidades operativas diferenciadas en la interfaz.
 */
enum class RolUsuario(
    val titulo: String,
    val descripcion: String,
    val dominioAutorizado: String,
    val nivelPrivilegio: Int,
    val puedeRegistrarFaena: Boolean,
    val puedeCambiarEstado: Boolean,
    val puedeGestionarTiposFaena: Boolean,
    val puedeGenerarPdf: Boolean,
    val puedeEliminarOrden: Boolean
) {
    OPERARIO_TERRENO(
        titulo = "Operario de terreno",
        descripcion = "Registro básico de faenas en terreno, captura de evidencia fotográfica y consulta de historial.",
        dominioAutorizado = "operario.biosur.cl",
        nivelPrivilegio = 1,
        puedeRegistrarFaena = true,
        puedeCambiarEstado = false,
        puedeGestionarTiposFaena = false,
        puedeGenerarPdf = false,
        puedeEliminarOrden = false
    ),
    SUPERVISOR_TERRENO(
        titulo = "Supervisor de terreno",
        descripcion = "Registro de servicios sanitarios, captura satelital GPS, evidencia fotográfica y actualización de estado.",
        dominioAutorizado = "biosur.cl",
        nivelPrivilegio = 2,
        puedeRegistrarFaena = true,
        puedeCambiarEstado = true,
        puedeGestionarTiposFaena = false,
        puedeGenerarPdf = true,
        puedeEliminarOrden = false
    ),
    JEFE_OPERACIONES(
        titulo = "Jefe de operaciones",
        descripcion = "Control operativo, creación de nuevos tipos de faena sanitaria, aprobación de estados y emisión de informes PDF.",
        dominioAutorizado = "operaciones.biosur.cl",
        nivelPrivilegio = 3,
        puedeRegistrarFaena = true,
        puedeCambiarEstado = true,
        puedeGestionarTiposFaena = true,
        puedeGenerarPdf = true,
        puedeEliminarOrden = false
    ),
    ADMINISTRADOR(
        titulo = "Administración central",
        descripcion = "Supervisión integral de faenas, gestión de catálogo de tipos, control de costos y eliminación de órdenes.",
        dominioAutorizado = "administracion.biosur.cl",
        nivelPrivilegio = 4,
        puedeRegistrarFaena = true,
        puedeCambiarEstado = true,
        puedeGestionarTiposFaena = true,
        puedeGenerarPdf = true,
        puedeEliminarOrden = true
    )
}

/**
 * Representación inmutable del usuario autenticado en la sesión activa.
 */
@Entity(tableName = "usuarios")
data class Usuario(
    @PrimaryKey
    val email: String,
    val nombre: String,
    val rol: RolUsuario,
    val telefono: String? = null,
    val zonaOperativa: String? = null
)