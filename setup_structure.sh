#!/usr/bin/env bash
set -e

BASE_PKG="com.example.ordinarioalansalinas"
BASE_DIR="app/src/main/java/com/example/ordinarioalansalinas"

if [ ! -d "$BASE_DIR" ]; then
  echo "Error: Ejecuta este script desde la raíz del proyecto (/home/snake052/AndroidStudioProjects/OrdinarioAlanSalinas)"
  exit 1
fi

# Función helper para crear archivos .kt sin sobrescribir los existentes
create_kt() {
  local rel_path="$1"
  local pkg_suffix="$2"
  local todo_text="$3"
  local full_path="$BASE_DIR/$rel_path"

  mkdir -p "$(dirname "$full_path")"

  if [ -f "$full_path" ]; then
    echo "Omitido (ya existe): $full_path"
    return
  fi

  local pkg_line="package $BASE_PKG"
  if [ -n "$pkg_suffix" ]; then
    pkg_line="package $BASE_PKG.$pkg_suffix"
  fi

  cat <<EOF > "$full_path"
$pkg_line

// TODO: $todo_text
EOF
  echo "Creado: $full_path"
}

# ==================== CORE ====================
create_kt "core/media/Base64ImageConverter.kt" "core.media" \
  "Redimensionar y comprimir imágenes (Bitmap/Uri) a JPEG ligero y convertirlas a String Base64 (y viceversa) para guardarlas en Firestore sin rebasar 1 MB."

create_kt "core/media/VideoDurationValidator.kt" "core.media" \
  "Extraer la duración con MediaMetadataRetriever y validar que los videos (grabados o de galería) duren estrictamente entre 5 y 15 segundos antes de aceptarlos."

create_kt "core/location/LocationHelper.kt" "core.location" \
  "Gestionar solicitud de permisos de ubicación y obtener coordenadas GPS actuales (FusedLocationProviderClient) como referencia aproximada para zonas exteriores."

# ==================== DATA: LOCAL (ROOM) ====================
create_kt "data/local/GuiDatabase.kt" "data.local" \
  "Base de datos Room (@Database) con todas las entidades, DAOs y RoomDatabase.Callback (onCreate) para precargar cuentas de prueba de los 4 roles y catálogo inicial de edificios, plantas, espacios y zonas exteriores."

create_kt "data/local/dao/UserDao.kt" "data.local.dao" \
  "Consultas Room (Flow y suspend) para leer, insertar, actualizar roles/permisos (delegación de catálogo) y activar/desactivar cuentas de usuario."

create_kt "data/local/dao/FacilityDao.kt" "data.local.dao" \
  "Consultas Room para el catálogo jerárquico: edificios, plantas por edificio, espacios por planta, zonas exteriores y búsqueda por código QR."

create_kt "data/local/dao/IncidentDao.kt" "data.local.dao" \
  "Consultas Room para incidencias (todas, por reportante, asignadas a trabajador, pendientes de sincronización) e inserción/lectura del historial de cambios de estado."

create_kt "data/local/dao/CatalogMetaDao.kt" "data.local.dao" \
  "Consultas Room para administrar categorías de incidencias (Electricidad, Plomería, etc.) y etiquetas."

create_kt "data/local/entity/UserEntity.kt" "data.local.entity" \
  "Entidad Room de usuario: id/uid, nombre, correo, rol (SUPERADMIN, COORDINATOR, WORKER, REPORTER), bandera canManageCatalog (delegación) y estado activo."

create_kt "data/local/entity/BuildingEntity.kt" "data.local.entity" \
  "Entidad Room para edificios del campus: remoteId, código/identificador, nombre, descripción, coordenadas opcionales y bandera active."

create_kt "data/local/entity/FloorEntity.kt" "data.local.entity" \
  "Entidad Room para plantas o niveles asociados a un buildingId."

create_kt "data/local/entity/SpaceEntity.kt" "data.local.entity" \
  "Entidad Room para espacios interiores (salón, laboratorio, oficina, baño, gimnasio, área común, otro) asociados a una planta y con su código QR único."

create_kt "data/local/entity/ExteriorZoneEntity.kt" "data.local.entity" \
  "Entidad Room para zonas exteriores (estacionamientos, jardines, andadores, canchas, accesos) con coordenadas para OSM y QR opcional."

create_kt "data/local/entity/IncidentEntity.kt" "data.local.entity" \
  "Entidad Room de incidencia: remoteId, título, descripción, categoría, ubicación resuelta, coordenadas, photoLocalUri, photoBase64, videoLocalUri, estado (Pendiente, En revisión, En proceso, Resuelta, Cancelada), reportante, trabajador asignado, timestamp y bandera isSynced."

create_kt "data/local/entity/IncidentHistoryEntity.kt" "data.local.entity" \
  "Entidad Room para trazabilidad: incidentId, estado anterior/nuevo, observaciones del trabajador, usuario que realizó el cambio, fecha/hora y bandera isSynced."

create_kt "data/local/entity/CategoryEntity.kt" "data.local.entity" \
  "Entidad Room para categorías y etiquetas dinámicas de incidencias."

# ==================== DATA: REMOTE (FIREBASE) ====================
create_kt "data/remote/AuthManager.kt" "data.remote" \
  "Wrapper de FirebaseAuth para login, registro, cierre de sesión y obtención del usuario/UID autenticado."

create_kt "data/remote/FirebaseDataSource.kt" "data.remote" \
  "Operaciones CRUD y sincronización con Cloud Firestore (usuarios, catálogo, incidencias e historial), apoyándose en Base64ImageConverter para fotos y excluyendo binarios de video."

create_kt "data/remote/dto/UserDto.kt" "data.remote.dto" \
  "DTO de Firestore para perfiles de usuario, roles y permisos delegados."

create_kt "data/remote/dto/BuildingDto.kt" "data.remote.dto" \
  "DTO de Firestore para documentos de edificios."

create_kt "data/remote/dto/FloorDto.kt" "data.remote.dto" \
  "DTO de Firestore para documentos de plantas/niveles."

create_kt "data/remote/dto/SpaceDto.kt" "data.remote.dto" \
  "DTO de Firestore para documentos de espacios interiores y su código QR."

create_kt "data/remote/dto/ExteriorZoneDto.kt" "data.remote.dto" \
  "DTO de Firestore para documentos de zonas exteriores."

create_kt "data/remote/dto/IncidentDto.kt" "data.remote.dto" \
  "DTO de Firestore para incidencias: incluye photoBase64 comprimida, metadatos (sin archivo pesado) del video local, estado y datos de ubicación."

create_kt "data/remote/dto/IncidentHistoryDto.kt" "data.remote.dto" \
  "DTO de Firestore para registrar quién cambió el estado de una incidencia, cuándo y con qué observaciones."

# ==================== DATA: MAPPERS ====================
create_kt "data/mapper/UserMapper.kt" "data.mapper" \
  "Funciones de extensión toDomain(), toEntity() y toDto() para convertir entre UserEntity, UserDto y el modelo de dominio User."

create_kt "data/mapper/FacilityMapper.kt" "data.mapper" \
  "Mappers (Room <-> Domain <-> Firestore DTO) para Building, Floor, Space y ExteriorZone."

create_kt "data/mapper/IncidentMapper.kt" "data.mapper" \
  "Mappers (Room <-> Domain <-> Firestore DTO) para Incident e IncidentHistoryEntry, manejando rutas locales y cadenas Base64."

# ==================== DATA: REPOSITORY IMPL ====================
create_kt "data/repository/AuthRepositoryImpl.kt" "data.repository" \
  "Implementación de AuthRepository: combina AuthManager, Firestore y UserDao para autenticar, sincronizar perfiles y administrar usuarios/roles."

create_kt "data/repository/FacilityRepositoryImpl.kt" "data.repository" \
  "Implementación de FacilityRepository: lee catálogo jerárquico desde Room (Flow), permite altas/ediciones/bajas y sincroniza cambios con Firestore."

create_kt "data/repository/IncidentRepositoryImpl.kt" "data.repository" \
  "Implementación Offline-First de IncidentRepository: guarda incidencias e historial primero en Room (isSynced=false), convierte fotos a Base64 y sincroniza con Firestore cuando hay conexión."

# ==================== DOMAIN ====================
create_kt "domain/model/User.kt" "domain.model" \
  "Modelo de dominio User y enum UserRole (SUPERADMIN, COORDINATOR, WORKER, REPORTER) con permisos de acceso."

create_kt "domain/model/FacilityModels.kt" "domain.model" \
  "Modelos de dominio Building, Floor, Space, ExteriorZone y LocationSelection (resultado unificado de QR, búsqueda guiada o GPS/OSM)."

create_kt "domain/model/Incident.kt" "domain.model" \
  "Modelo de dominio Incident y enum IncidentStatus (Pendiente, En revisión, En proceso, Resuelta, Cancelada)."

create_kt "domain/model/IncidentHistoryEntry.kt" "domain.model" \
  "Modelo de dominio para cada movimiento en el historial de atención de una incidencia."

create_kt "domain/repository/AuthRepository.kt" "domain.repository" \
  "Interfaz de dominio para autenticación, consulta de perfil activo y gestión de cuentas/roles."

create_kt "domain/repository/FacilityRepository.kt" "domain.repository" \
  "Interfaz de dominio para consultar y administrar edificios, plantas, espacios, zonas exteriores, categorías y búsqueda por QR."

create_kt "domain/repository/IncidentRepository.kt" "domain.repository" \
  "Interfaz de dominio para crear reportes, observar incidencias por rol, actualizar estados/observaciones y ejecutar sincronización."

# ==================== UI: NAVIGATION & COMPONENTS ====================
create_kt "ui/navigation/AppNav.kt" "ui.navigation" \
  "Grafo de navegación de Jetpack Compose (NavHost) con rutas y restricción de pantallas/acciones según el rol del usuario."

create_kt "ui/components/OsmMapView.kt" "ui.components" \
  "Componente Composable con AndroidView y osmdroid (caché local de tiles en cacheDir) para mostrar ubicación GPS, zonas exteriores y marcadores de incidencias."

create_kt "ui/components/QrScannerSheet.kt" "ui.components" \
  "Componente de escaneo de códigos QR (CameraX + ML Kit) que consulta el catálogo y muestra la ubicación detectada para confirmar o complementar."

create_kt "ui/components/Base64ImageView.kt" "ui.components" \
  "Componente Composable que renderiza evidencias fotográficas ya sea desde Uri local o decodificando el String Base64 proveniente de Firestore."

# ==================== UI: VIEWMODELS ====================
create_kt "ui/viewmodel/AuthViewModel.kt" "ui.viewmodel" \
  "ViewModel para login, registro, sesión activa, cierre de sesión y administración de cuentas/roles por el Superadministrador."

create_kt "ui/viewmodel/CatalogViewModel.kt" "ui.viewmodel" \
  "ViewModel para CRUD jerárquico de edificios, plantas, espacios, zonas exteriores, generación/asociación de QR y categorías."

create_kt "ui/viewmodel/IncidentFormViewModel.kt" "ui.viewmodel" \
  "ViewModel del flujo de creación de incidencia: selección de ubicación (QR, cascada o OSM/GPS), captura de foto, validación de video (5-15 s) y guardado offline/online."

create_kt "ui/viewmodel/IncidentListViewModel.kt" "ui.viewmodel" \
  "ViewModel para listar incidencias según perfil, ver detalle/historial, asignar trabajador, actualizar estado/observaciones y disparar sincronización Room <-> Firestore."

# ==================== UI: SCREENS ====================
create_kt "ui/screens/LoginScreen.kt" "ui.screens" \
  "Pantalla Material 3 de inicio de sesión, registro y accesos rápidos opcionales para cuentas de prueba de los 4 perfiles."

create_kt "ui/screens/HomeByRoleScreen.kt" "ui.screens" \
  "Pantalla principal adaptativa según el rol (Superadmin, Coordinador, Trabajador, Reportante) con indicadores de estado de conexión y sincronización."

create_kt "ui/screens/LocationSelectorScreen.kt" "ui.screens" \
  "Pantalla con 3 modos de identificación de lugar: escaneo QR, búsqueda manual guiada (Edificio -> Planta -> Espacio / Exterior) y mapa OSM con GPS."

create_kt "ui/screens/CreateIncidentScreen.kt" "ui.screens" \
  "Formulario Material 3 para registrar incidencia con categoría, descripción, adjunto de fotografía y grabación/selección de video validado (5-15 s)."

create_kt "ui/screens/IncidentDetailScreen.kt" "ui.screens" \
  "Pantalla de detalle y seguimiento: muestra ubicación (texto + OsmMapView), foto/video adjunto, historial de cambios y controles de cambio de estado para mantenimiento."

create_kt "ui/screens/CatalogAdminScreen.kt" "ui.screens" \
  "Pantalla de administración del catálogo de instalaciones, códigos QR, categorías y gestión de usuarios/delegación."

echo ""
echo "¡Listo! Estructura creada en $BASE_DIR"
