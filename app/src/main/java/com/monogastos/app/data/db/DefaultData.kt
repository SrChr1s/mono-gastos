package com.monogastos.app.data.db

import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase

/** Categorías que se crean con la base de datos. Las claves de ícono las resuelve `CategoryIcons`. */
object DefaultData {
    data class Seed(val name: String, val iconKey: String, val colorArgb: Long)

    val categories = listOf(
        Seed("Comida", "restaurant", 0xFFE57373),
        Seed("Transporte", "bus", 0xFF64B5F6),
        Seed("Hogar", "home", 0xFFA1887F),
        Seed("Servicios", "bolt", 0xFFFFB74D),
        Seed("Salud", "health", 0xFF4DB6AC),
        Seed("Ocio", "movie", 0xFFBA68C8),
        Seed("Compras", "shopping", 0xFFF06292),
        Seed("Educación", "school", 0xFF7986CB),
        Seed("Otros gastos", "category", 0xFF90A4AE),
    )

    val seedCallback = object : RoomDatabase.Callback() {
        override fun onCreate(db: SupportSQLiteDatabase) {
            categories.forEach { c ->
                db.execSQL(
                    "INSERT INTO categories (name, iconKey, colorArgb, archived) VALUES (?, ?, ?, 0)",
                    arrayOf<Any>(c.name, c.iconKey, c.colorArgb),
                )
            }
        }
    }
}
