package com.example.ordinarioalansalinas.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.withTransaction
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.ordinarioalansalinas.data.local.dao.CatalogMetaDao
import com.example.ordinarioalansalinas.data.local.dao.FacilityDao
import com.example.ordinarioalansalinas.data.local.dao.IncidentDao
import com.example.ordinarioalansalinas.data.local.dao.UserDao
import com.example.ordinarioalansalinas.data.local.entity.BuildingEntity
import com.example.ordinarioalansalinas.data.local.entity.CategoryEntity
import com.example.ordinarioalansalinas.data.local.entity.ExteriorZoneEntity
import com.example.ordinarioalansalinas.data.local.entity.FacultyEntity
import com.example.ordinarioalansalinas.data.local.entity.FloorEntity
import com.example.ordinarioalansalinas.data.local.entity.IncidentEntity
import com.example.ordinarioalansalinas.data.local.entity.IncidentHistoryEntity
import com.example.ordinarioalansalinas.data.local.entity.SpaceEntity
import com.example.ordinarioalansalinas.data.local.entity.UserEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

private data class CampusBuildingSeed(
    val code: String,
    val name: String,
    val latitude: Double,
    val longitude: Double,
)

private val CAMPUS_BUILDINGS = listOf(
    CampusBuildingSeed("ING", "Facultad de Ingeniería", 19.2830, -99.6760),
    CampusBuildingSeed("QUI", "Facultad de Química", 19.2827, -99.6755),
    CampusBuildingSeed("CIE", "Facultad de Ciencias", 19.2825, -99.6767),
    CampusBuildingSeed("MED", "Facultad de Medicina", 19.2822, -99.6771),
    CampusBuildingSeed("ODO", "Facultad de Odontología", 19.2819, -99.6764),
    CampusBuildingSeed("CON", "Facultad de Contaduría y Administración", 19.2835, -99.6768),
    CampusBuildingSeed("DER", "Facultad de Derecho", 19.2838, -99.6761),
    CampusBuildingSeed("HUM", "Facultad de Humanidades", 19.2840, -99.6755),
    CampusBuildingSeed("ARD", "Facultad de Arquitectura y Diseño", 19.2818, -99.6757),
    CampusBuildingSeed("CPS", "Facultad de Ciencias Políticas y Sociales", 19.2842, -99.6765),
    CampusBuildingSeed("GEO", "Facultad de Geografía", 19.2833, -99.6773),
    CampusBuildingSeed("ECO", "Facultad de Economía", 19.2829, -99.6776),
    CampusBuildingSeed("REC", "Rectoría y Biblioteca Central", 19.2845, -99.6759),
)

private data class ExteriorZoneSeed(
    val id: String,
    val name: String,
    val description: String,
    val latitude: Double,
    val longitude: Double,
    val qrCode: String,
)

private val CAMPUS_EXTERIOR_ZONES = listOf(
    ExteriorZoneSeed(
        "cu-toluca-zone-cerro-coatepec",
        "Cerro de Coatepec",
        "Zona exterior de Ciudad Universitaria",
        19.2850,
        -99.6748,
        "UAEMEX-CU-TOL-ZONA-COATEPEC",
    ),
    ExteriorZoneSeed(
        "cu-toluca-zone-plaza",
        "Plaza central",
        "Explanada y andadores de Ciudad Universitaria",
        19.2837,
        -99.6758,
        "UAEMEX-CU-TOL-ZONA-PLAZA",
    ),
    ExteriorZoneSeed(
        "cu-toluca-zone-estadio",
        "Estadio Universitario Alberto Chivo Córdoba",
        "Zona exterior del complejo universitario",
        19.2860,
        -99.6765,
        "UAEMEX-CU-TOL-ZONA-ESTADIO",
    ),
    ExteriorZoneSeed(
        "cu-toluca-zone-parking-norte",
        "Estacionamiento norte",
        "Accesos y estacionamiento del campus",
        19.2851,
        -99.6761,
        "UAEMEX-CU-TOL-ZONA-EST-NORTE",
    ),
    ExteriorZoneSeed(
        "cu-toluca-zone-andador",
        "Andador universitario",
        "Andador peatonal entre facultades",
        19.2829,
        -99.6750,
        "UAEMEX-CU-TOL-ZONA-ANDADOR",
    ),
    ExteriorZoneSeed(
        "cu-toluca-zone-acceso",
        "Acceso principal",
        "Acceso peatonal a Ciudad Universitaria",
        19.2815,
        -99.6760,
        "UAEMEX-CU-TOL-ZONA-ACCESO",
    ),
)

private fun campusFacultyId(code: String): String = "cu-toluca-faculty-${code.lowercase()}"

private fun insertSeedSpaces(
    db: SupportSQLiteDatabase,
    floorId: String,
    facultyId: String,
    buildingSuffix: String,
) {
    listOf(
        Triple("Aula 1", "SALÓN", "aula-1"),
        Triple("Laboratorio", "LABORATORIO", "laboratorio"),
        Triple("Sanitarios", "BAÑO", "sanitarios"),
    ).forEach { (name, type, qrName) ->
        db.execSQL(
            "INSERT OR IGNORE INTO spaces " +
                    "(id, remoteId, floorId, name, type, qrCode, coordinatorUserId, isActive, isSynced) " +
                    "VALUES (?, NULL, ?, ?, ?, ?, NULL, 1, 0)",
            arrayOf<Any?>(
                "$floorId-$qrName",
                floorId,
                name,
                type,
                "UAEMEX-CU-TOL-$facultyId-$buildingSuffix-$qrName",
            ),
        )
    }
}

@Database(
    entities = [
        UserEntity::class,
        FacultyEntity::class,
        BuildingEntity::class,
        FloorEntity::class,
        SpaceEntity::class,
        ExteriorZoneEntity::class,
        CategoryEntity::class,
        IncidentEntity::class,
        IncidentHistoryEntity::class,
    ],
    version = 5,
    exportSchema = false,
)
abstract class GuiDatabase : RoomDatabase() {
    abstract fun userDao(): UserDao

    abstract fun facilityDao(): FacilityDao

    abstract fun catalogMetaDao(): CatalogMetaDao

    abstract fun incidentDao(): IncidentDao

    companion object {
        private const val DATABASE_NAME = "ordinario_alan_salinas.db"
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE incidents ADD COLUMN videoLocalUri TEXT")
                db.execSQL("ALTER TABLE incidents ADD COLUMN videoDurationSec INTEGER")
            }
        }
        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE spaces ADD COLUMN coordinatorUserId TEXT")
                db.execSQL("UPDATE users SET email = 'superadmin@uamex.mx' WHERE id = 'demo-superadmin'")
                db.execSQL("UPDATE users SET email = 'coordinator@uamex.mx' WHERE id = 'demo-coordinator'")
                db.execSQL("UPDATE users SET email = 'worker@uamex.mx' WHERE id = 'demo-worker'")
                db.execSQL("UPDATE users SET email = 'reporter@uamex.mx' WHERE id = 'demo-reporter'")
            }
        }
        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS faculties (" +
                            "id TEXT NOT NULL, remoteId TEXT, code TEXT NOT NULL, name TEXT NOT NULL, " +
                            "description TEXT, latitude REAL, longitude REAL, isActive INTEGER NOT NULL, " +
                            "isSynced INTEGER NOT NULL, PRIMARY KEY(id))",
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_faculties_code ON faculties(code)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_faculties_remoteId ON faculties(remoteId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_faculties_isSynced ON faculties(isSynced)")
                db.execSQL("ALTER TABLE buildings ADD COLUMN facultyId TEXT NOT NULL DEFAULT ''")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_buildings_facultyId ON buildings(facultyId)")
                db.execSQL(
                    "INSERT OR IGNORE INTO faculties " +
                            "(id, remoteId, code, name, description, latitude, longitude, isActive, isSynced) " +
                            "VALUES ('cu-toluca-faculty-unassigned', NULL, 'SIN', 'Facultad sin clasificar', " +
                            "'Edificio migrado sin facultad de origen', NULL, NULL, 1, 0)",
                )
                db.execSQL(
                    "DELETE FROM spaces WHERE floorId IN (SELECT id FROM floors WHERE buildingId = 'demo-building-main')",
                )
                db.execSQL("DELETE FROM floors WHERE buildingId = 'demo-building-main'")
                db.execSQL("DELETE FROM buildings WHERE id = 'demo-building-main'")
                db.execSQL("DELETE FROM exterior_zones WHERE id IN ('demo-zone-garden', 'demo-zone-parking')")

                CAMPUS_BUILDINGS.forEach { faculty ->
                    val facultyId = campusFacultyId(faculty.code)
                    db.execSQL(
                        "INSERT OR IGNORE INTO faculties " +
                                "(id, remoteId, code, name, description, latitude, longitude, isActive, isSynced) " +
                                "VALUES (?, NULL, ?, ?, 'Ciudad Universitaria, Toluca', ?, ?, 1, 0)",
                        arrayOf<Any?>(
                            facultyId,
                            faculty.code,
                            faculty.name,
                            faculty.latitude,
                            faculty.longitude,
                        ),
                    )

                    listOf("A", "B", "C", "D").forEach { suffix ->
                        val buildingId = if (suffix == "A") {
                            "cu-toluca-${faculty.code.lowercase()}"
                        } else {
                            "$facultyId-building-${suffix.lowercase()}"
                        }
                        if (suffix == "A") {
                            db.execSQL(
                                "UPDATE buildings SET facultyId = ?, code = ?, name = 'Edificio A', isSynced = 0 WHERE id = ?",
                                arrayOf<Any?>(facultyId, "${faculty.code}-A", buildingId),
                            )
                            db.execSQL(
                                "UPDATE floors SET isSynced = 0 WHERE buildingId = ?",
                                arrayOf(buildingId),
                            )
                            db.execSQL(
                                "UPDATE spaces SET isSynced = 0 WHERE floorId IN " +
                                        "(SELECT id FROM floors WHERE buildingId = ?)",
                                arrayOf(buildingId),
                            )
                        }
                        db.execSQL(
                            "INSERT OR IGNORE INTO buildings " +
                                    "(id, remoteId, facultyId, code, name, description, latitude, longitude, " +
                                    "isActive, isSynced) VALUES (?, NULL, ?, ?, ?, ?, ?, ?, 1, 0)",
                            arrayOf<Any?>(
                                buildingId,
                                facultyId,
                                "${faculty.code}-$suffix",
                                "Edificio $suffix",
                                faculty.name,
                                faculty.latitude,
                                faculty.longitude,
                            ),
                        )
                        val floorId = "$buildingId-pb"
                        db.execSQL(
                            "INSERT OR IGNORE INTO floors " +
                                    "(id, remoteId, buildingId, name, level, isActive, isSynced) " +
                                    "VALUES (?, NULL, ?, 'Planta baja', 0, 1, 0)",
                            arrayOf<Any?>(floorId, buildingId),
                        )
                        insertSeedSpaces(db, floorId, facultyId, suffix)
                        if (suffix == "A") {
                            val upperFloorId = "$buildingId-p1"
                            db.execSQL(
                                "INSERT OR IGNORE INTO floors " +
                                        "(id, remoteId, buildingId, name, level, isActive, isSynced) " +
                                        "VALUES (?, NULL, ?, 'Planta 1', 1, 1, 0)",
                                arrayOf<Any?>(upperFloorId, buildingId),
                            )
                            insertSeedSpaces(db, upperFloorId, facultyId, suffix)
                        }
                    }
                }
                db.execSQL(
                    "UPDATE buildings SET facultyId = 'cu-toluca-faculty-unassigned' WHERE facultyId = ''",
                )
                CAMPUS_EXTERIOR_ZONES.forEach { zone ->
                    db.execSQL(
                        "INSERT OR IGNORE INTO exterior_zones " +
                                "(id, remoteId, name, description, latitude, longitude, qrCode, isActive, isSynced) " +
                                "VALUES (?, NULL, ?, ?, ?, ?, ?, 1, 1)",
                        arrayOf<Any?>(
                            zone.id,
                            zone.name,
                            zone.description,
                            zone.latitude,
                            zone.longitude,
                            zone.qrCode,
                        ),
                    )
                }
            }
        }
        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE faculties ADD COLUMN coordinatorUserId TEXT")
                db.execSQL(
                    "ALTER TABLE users ADD COLUMN canCreateWorkers INTEGER NOT NULL DEFAULT 0",
                )
            }
        }

        @Volatile
        private var instance: GuiDatabase? = null

        fun getDatabase(context: Context): GuiDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    GuiDatabase::class.java,
                    DATABASE_NAME,
                )
                    .addMigrations(MIGRATION_1_2)
                    .addMigrations(MIGRATION_2_3)
                    .addMigrations(MIGRATION_3_4)
                    .addMigrations(MIGRATION_4_5)
                    .addCallback(SeedCallback())
                    .build()
                    .also { instance = it }
            }
    }

    private class SeedCallback : Callback() {
        override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
            super.onCreate(db)
            CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                val database = requireNotNull(instance) {
                    "GuiDatabase singleton must be initialized before database creation callback"
                }
                database.withTransaction {
                    database.catalogMetaDao().insertCategories(
                        listOf(
                            CategoryEntity(
                                id = "category-electricity",
                                name = "Electricidad",
                                description = "Luminarias, contactos y cableado",
                                isSynced = false,
                            ),
                            CategoryEntity(
                                id = "category-plumbing",
                                name = "Plomería",
                                description = "Fugas, llaves y sanitarios",
                                isSynced = true,
                            ),
                            CategoryEntity(
                                id = "category-furniture",
                                name = "Mobiliario",
                                description = "Escritorios, sillas y equipo fijo",
                                isSynced = true,
                            ),
                            CategoryEntity(
                                id = "category-cleaning",
                                name = "Limpieza",
                                description = "Aseo y manejo de residuos",
                                isSynced = true,
                            ),
                            CategoryEntity(
                                id = "category-other",
                                name = "Otro",
                                description = "Incidencias de otra categoría",
                                isSynced = true,
                            ),
                        ),
                    )

                    database.facilityDao().insertFaculties(
                        CAMPUS_BUILDINGS.map { faculty ->
                            FacultyEntity(
                                id = campusFacultyId(faculty.code),
                                code = faculty.code,
                                name = faculty.name,
                                description = "Ciudad Universitaria, Toluca",
                                latitude = faculty.latitude,
                                longitude = faculty.longitude,
                                isSynced = false,
                            )
                        } + FacultyEntity(
                            id = "cu-toluca-faculty-unassigned",
                            code = "SIN",
                            name = "Edificios sin facultad asignada",
                            description = "Ubicación pendiente de clasificar",
                            isSynced = false,
                        ),
                    )
                    val buildingEntities = CAMPUS_BUILDINGS.flatMap { faculty ->
                        listOf("A", "B", "C", "D").map { suffix ->
                            BuildingEntity(
                                id = if (suffix == "A") {
                                    "cu-toluca-${faculty.code.lowercase()}"
                                } else {
                                    "${campusFacultyId(faculty.code)}-building-${suffix.lowercase()}"
                                },
                                facultyId = campusFacultyId(faculty.code),
                                code = "${faculty.code}-$suffix",
                                name = "Edificio $suffix",
                                description = faculty.name,
                                latitude = faculty.latitude,
                                longitude = faculty.longitude,
                                isSynced = false,
                            )
                        }
                    }
                    database.facilityDao().insertBuildings(buildingEntities)

                    val floorEntities = buildingEntities.flatMap { building ->
                        val floorSuffixes = if (building.code.endsWith("-A")) {
                            listOf("pb" to "Planta baja", "p1" to "Planta 1")
                        } else {
                            listOf("pb" to "Planta baja")
                        }
                        floorSuffixes.mapIndexed { index, (suffix, name) ->
                            FloorEntity(
                                id = "${building.id}-$suffix",
                                buildingId = building.id,
                                name = name,
                                level = index,
                                isSynced = false,
                            )
                        }
                    }
                    database.facilityDao().insertFloors(floorEntities)
                    database.facilityDao().insertSpaces(
                        floorEntities.flatMap { floor ->
                            listOf(
                                Triple("Aula 1", "SALÓN", "aula-1"),
                                Triple("Laboratorio", "LABORATORIO", "laboratorio"),
                                Triple("Sanitarios", "BAÑO", "sanitarios"),
                            ).map { (name, type, qrName) ->
                                SpaceEntity(
                                    id = "${floor.id}-$qrName",
                                    floorId = floor.id,
                                    name = name,
                                    type = type,
                                    qrCode = "UAEMEX-CU-TOL-${floor.id}-$qrName",
                                    isSynced = false,
                                )
                            }
                        },
                    )
                    database.facilityDao().insertExteriorZones(
                        CAMPUS_EXTERIOR_ZONES.map { zone ->
                            ExteriorZoneEntity(
                                id = zone.id,
                                name = zone.name,
                                description = zone.description,
                                latitude = zone.latitude,
                                longitude = zone.longitude,
                                qrCode = zone.qrCode,
                                isSynced = true,
                            )
                        },
                    )
                }
            }
        }
    }
}