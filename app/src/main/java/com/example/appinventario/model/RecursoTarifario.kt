package com.example.appinventario.model

/** Categorías operativas de recursos utilizados en terreno por Biosur SpA. */
enum class CategoriaRecurso(val etiqueta: String) {
    PERSONAL("Personal"),
    EQUIPO("Equipos"),
    MATERIAL("Materiales")
}

/**
 * Clase base abstracta de POO (herencia y polimorfismo) que modela cualquier recurso
 * operativo facturable en una faena sanitaria de Biosur SpA.
 */
abstract class RecursoOperativo(
    open val id: String,
    open val nombre: String,
    open val categoria: CategoriaRecurso,
    open val valorUnitarioClp: Double
) {
    /** Cálculo polimórfico del costo total según la naturaleza del recurso y las horas de turno. */
    abstract fun calcularCosto(horasFaena: Double = 1.0): Double

    /** Resumen técnico sobreescribible para trazabilidad operativa. */
    open fun resumenTecnico(): String = "[${categoria.etiqueta}] $nombre"
}

/** Subclase concreta para personal técnico: aplica recargo de turno extendido sobre 8 horas. */
class RecursoPersonal(
    override val id: String,
    override val nombre: String,
    override val valorUnitarioClp: Double,
    val recargoHoraExtraClp: Double = 8000.0
) : RecursoOperativo(id, nombre, CategoriaRecurso.PERSONAL, valorUnitarioClp) {

    override fun calcularCosto(horasFaena: Double): Double {
        val horasExtra = (horasFaena - 8.0).coerceAtLeast(0.0)
        return valorUnitarioClp + (horasExtra * recargoHoraExtraClp)
    }

    override fun resumenTecnico(): String = "${super.resumenTecnico()} (personal calificado)"
}

/** Subclase concreta para maquinaria y equipos: incorpora costo de movilización/mantención. */
class RecursoEquipo(
    override val id: String,
    override val nombre: String,
    override val valorUnitarioClp: Double,
    val costoMantencionBaseClp: Double = 0.0
) : RecursoOperativo(id, nombre, CategoriaRecurso.EQUIPO, valorUnitarioClp) {

    override fun calcularCosto(horasFaena: Double): Double = valorUnitarioClp + costoMantencionBaseClp

    override fun resumenTecnico(): String = "${super.resumenTecnico()} (maquinaria en terreno)"
}

/** Subclase concreta para materiales e insumos consumibles de tarifa fija. */
class RecursoMaterial(
    override val id: String,
    override val nombre: String,
    override val valorUnitarioClp: Double
) : RecursoOperativo(id, nombre, CategoriaRecurso.MATERIAL, valorUnitarioClp) {

    override fun calcularCosto(horasFaena: Double): Double = valorUnitarioClp
}

/** Alias de compatibilidad para la interfaz y pruebas existentes. */
typealias RecursoTarifario = RecursoOperativo

/** Catálogo polimórfico predefinido de materiales, personal y equipos con tarifa unitaria propia. */
object CatalogoRecursosBiosur {
    val recursos: List<RecursoOperativo> = listOf(
        RecursoPersonal("PER_CUADRILLA", "Cuadrilla técnica (2 operarios)", 45000.0),
        RecursoEquipo("EQ_LIMPIAFOSAS", "Camión limpiafosas", 120000.0),
        RecursoEquipo("EQ_BOMBA", "Bomba sumergible / hidrojet", 55000.0),
        RecursoMaterial("MAT_QUIMICOS", "Insumos químicos biodegradables", 35000.0)
    )

    fun calcularTotal(idsSeleccionados: Set<String>, horasFaena: Double = 1.0): Double =
        recursos.filter { it.id in idsSeleccionados }.sumOf { it.calcularCosto(horasFaena) }
}
