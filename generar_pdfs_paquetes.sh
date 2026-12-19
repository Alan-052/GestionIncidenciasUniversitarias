#!/bin/bash

# Directorio base del proyecto Android
#PROJECT_DIR="/home/snake052/AndroidStudioProjects/PASCM1PEvaluacinPrctica"
PROJECT_DIR="/home/snake052/AndroidStudioProjects/OrdinarioAlanSalinas"
# Directorio de destino para los PDFs
OUTPUT_DIR="/home/snake052/Documents/Universidad/7mo/Android/codigoViejoPetR"

# Crear directorio de salida si no existe
mkdir -p "$OUTPUT_DIR"
mkdir -p "$OUTPUT_DIR/temp_md"

# Navegar al directorio del proyecto
cd "$PROJECT_DIR" || exit 1

echo "Iniciando la extracción y empaquetado a PDF por paquete..."

# Buscar todas las carpetas que contengan archivos .kt (Kotlin) dentro de 'app/src/main/java'
# Ajusta la ruta base si tu estructura de paquetes está en otra subruta
SRC_PATH="app/src/main/java"

if [ ! -d "$SRC_PATH" ]; then
    # Si no usa la estructura estándar de gradle exacta, buscamos desde la raiz actual
    SRC_PATH="."
fi

# Encontrar directorios que contengan archivos .kt
find "$SRC_PATH" -type f -name "*.kt" -exec dirname {} \; | sort -u | while read -r pkg_path; do
    # Obtener un nombre limpio para el PDF basado en la ruta del paquete
    pkg_name=$(echo "$pkg_path" | tr '/' '_')
    md_file="$OUTPUT_DIR/temp_md/${pkg_name}.md"
    pdf_file="$OUTPUT_DIR/Paquete_${pkg_name}.pdf"

    echo "Procesando paquete: $pkg_path"

    # Crear la cabecera del archivo Markdown para este paquete
    echo "# Código fuente del paquete: $pkg_path" > "$md_file"
    echo "" >> "$md_file"

    # Recorrer cada archivo .kt en este directorio específico
    for file in "$pkg_path"/*.kt; do
        if [ -f "$file" ]; then
            filename=$(basename "$file")
            echo "Agregando archivo: $filename"
            
            # Agregar título por archivo
            echo "## Archivo: $filename" >> "$md_file"
            echo '```kotlin' >> "$md_file"
            cat "$file" >> "$md_file"
            echo '```' >> "$md_file"
            echo "" >> "$md_file"
            echo "---" >> "$md_file"
            echo "" >> "$md_file"
        fi
    done

    # Convertir el Markdown consolidado del paquete a PDF usando pandoc
    if [ -f "$md_file" ]; then
        pandoc "$md_file" -o "$pdf_file" --pdf-engine=wkhtmltopdf 2>/dev/null || pandoc "$md_file" -o "$pdf_file"
        echo "-> Generado PDF: $pdf_file"
    fi
done

# Limpiar archivos temporales de markdown
rm -rf "$OUTPUT_DIR/temp_md"

echo "¡Proceso finalizado con éxito! Los PDFs se encuentran en: $OUTPUT_DIR"
