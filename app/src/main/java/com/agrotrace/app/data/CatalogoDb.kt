package com.agrotrace.app.data

import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase

/**
 * Tablas del catálogo de plaguicidas y cultivos dentro de agrotrace.db (versión 3 del esquema).
 * Se llenan con los datos de [Catalogo] al instalar la app o al actualizar desde la versión 2.
 */
object CatalogoDb {

    /** Qué controla cada categoría (acción del plaguicida). */
    private val ACCION = mapOf(
        Categoria.INSECTICIDA to "Controla insectos plaga",
        Categoria.FUNGICIDA to "Controla enfermedades causadas por hongos",
        Categoria.BACTERICIDA to "Controla enfermedades causadas por bacterias",
        Categoria.HERBICIDA to "Controla malezas",
        Categoria.ACARICIDA to "Controla ácaros",
        Categoria.NEMATICIDA to "Controla nematodos del suelo"
    )

    fun crearTablas(db: SQLiteDatabase) {
        db.execSQL(
            """CREATE TABLE categorias(
                id INTEGER PRIMARY KEY,
                nombre TEXT NOT NULL UNIQUE,
                accion TEXT NOT NULL)"""
        )
        db.execSQL(
            """CREATE TABLE ingredientes_activos(
                id INTEGER PRIMARY KEY,
                nombre TEXT NOT NULL UNIQUE,
                clase_quimica TEXT NOT NULL,
                toxicidad TEXT NOT NULL CHECK (toxicidad IN ('BAJA','MEDIA','ALTA')),
                restringido INTEGER NOT NULL DEFAULT 0)"""
        )
        db.execSQL(
            """CREATE TABLE plaguicidas(
                id INTEGER PRIMARY KEY,
                ingrediente_id INTEGER NOT NULL REFERENCES ingredientes_activos(id),
                formulacion TEXT NOT NULL,
                unidad TEXT NOT NULL CHECK (unidad IN ('L','kg')),
                dosis_min REAL NOT NULL,
                dosis_max REAL NOT NULL,
                carencia_dias INTEGER NOT NULL,
                reentrada_horas INTEGER NOT NULL,
                reaplicacion_dias INTEGER NOT NULL,
                max_aplicaciones_ciclo INTEGER NOT NULL,
                lmr REAL NOT NULL,
                temp_max REAL,
                viento_max REAL,
                en_caldo INTEGER NOT NULL DEFAULT 1,
                CHECK (dosis_min <= dosis_max))"""
        )
        db.execSQL(
            """CREATE TABLE plaguicida_categoria(
                plaguicida_id INTEGER NOT NULL REFERENCES plaguicidas(id),
                categoria_id INTEGER NOT NULL REFERENCES categorias(id),
                PRIMARY KEY (plaguicida_id, categoria_id))"""
        )
        db.execSQL(
            """CREATE TABLE plagas_objetivo(
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                plaguicida_id INTEGER NOT NULL REFERENCES plaguicidas(id),
                plaga TEXT NOT NULL)"""
        )
        db.execSQL(
            """CREATE TABLE restricciones(
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                plaguicida_id INTEGER NOT NULL REFERENCES plaguicidas(id),
                descripcion TEXT NOT NULL)"""
        )
        db.execSQL(
            """CREATE TABLE equipo_proteccion(
                id INTEGER PRIMARY KEY,
                nombre TEXT NOT NULL UNIQUE)"""
        )
        db.execSQL(
            """CREATE TABLE plaguicida_epp(
                plaguicida_id INTEGER NOT NULL REFERENCES plaguicidas(id),
                epp_id INTEGER NOT NULL REFERENCES equipo_proteccion(id),
                PRIMARY KEY (plaguicida_id, epp_id))"""
        )
        db.execSQL(
            """CREATE TABLE cultivos(
                id INTEGER PRIMARY KEY,
                nombre TEXT NOT NULL UNIQUE,
                familia TEXT NOT NULL,
                tipo TEXT NOT NULL,
                ciclo_dias INTEGER NOT NULL,
                solo_baja_toxicidad INTEGER NOT NULL DEFAULT 0,
                notas TEXT NOT NULL DEFAULT '')"""
        )
        db.execSQL(
            """CREATE TABLE plaguicida_cultivo(
                plaguicida_id INTEGER NOT NULL REFERENCES plaguicidas(id),
                cultivo_id INTEGER NOT NULL REFERENCES cultivos(id),
                PRIMARY KEY (plaguicida_id, cultivo_id))"""
        )
    }

    fun sembrar(db: SQLiteDatabase) {
        db.beginTransaction()
        try {
            Categoria.entries.forEach { c ->
                db.insertOrThrow("categorias", null, ContentValues().apply {
                    put("id", c.ordinal + 1); put("nombre", c.etiqueta); put("accion", ACCION.getValue(c))
                })
            }
            Epp.entries.forEach { e ->
                db.insertOrThrow("equipo_proteccion", null, ContentValues().apply {
                    put("id", e.ordinal + 1); put("nombre", e.etiqueta)
                })
            }
            Catalogo.cultivos.forEach { c ->
                db.insertOrThrow("cultivos", null, ContentValues().apply {
                    put("id", c.id); put("nombre", c.nombre); put("familia", c.familia); put("tipo", c.tipo)
                    put("ciclo_dias", c.cicloDias); put("solo_baja_toxicidad", if (c.soloBajaToxicidad) 1 else 0); put("notas", c.notas)
                })
            }
            Catalogo.productos.forEach { p ->
                db.insertOrThrow("ingredientes_activos", null, ContentValues().apply {
                    put("id", p.id); put("nombre", p.nombre); put("clase_quimica", p.clase)
                    put("toxicidad", p.toxicidad.name); put("restringido", if (p.restringido) 1 else 0)
                })
                db.insertOrThrow("plaguicidas", null, ContentValues().apply {
                    put("id", p.id); put("ingrediente_id", p.id); put("formulacion", p.formulacion)
                    put("unidad", p.unidad.principal); put("dosis_min", p.dosisMin); put("dosis_max", p.dosisMax)
                    put("carencia_dias", p.carenciaDias); put("reentrada_horas", p.reentradaHoras)
                    put("reaplicacion_dias", p.reaplicacionDias); put("max_aplicaciones_ciclo", p.maxAplicacionesCiclo)
                    put("lmr", p.lmr); put("temp_max", p.tempMax); put("viento_max", p.vientoMax)
                    put("en_caldo", if (p.enCaldo) 1 else 0)
                })
                p.categorias.forEach { c ->
                    db.insertOrThrow("plaguicida_categoria", null, ContentValues().apply {
                        put("plaguicida_id", p.id); put("categoria_id", c.ordinal + 1)
                    })
                }
                p.usos.forEach { u ->
                    db.insertOrThrow("plagas_objetivo", null, ContentValues().apply { put("plaguicida_id", p.id); put("plaga", u) })
                }
                p.restricciones.forEach { r ->
                    db.insertOrThrow("restricciones", null, ContentValues().apply { put("plaguicida_id", p.id); put("descripcion", r) })
                }
                p.epp.forEach { e ->
                    db.insertOrThrow("plaguicida_epp", null, ContentValues().apply { put("plaguicida_id", p.id); put("epp_id", e.ordinal + 1) })
                }
                p.cultivosPermitidos.sorted().forEach { cid ->
                    db.insertOrThrow("plaguicida_cultivo", null, ContentValues().apply { put("plaguicida_id", p.id); put("cultivo_id", cid) })
                }
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }
}
