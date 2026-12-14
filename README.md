# EventoITCH

Sistema web escolar para publicar eventos, administrar inscripciones, registrar asistencias por sesión y generar constancias.

## Tecnologías

- Java 17 y Spring Boot
- Thymeleaf para las páginas web
- MySQL 8.4
- Docker y Docker Compose
- QR para identificar pases y registrar participación

## Ejecutar con Docker

Requisitos: Docker Desktop instalado y con el motor iniciado.

1. Si todavía no existe `.env`, copia la plantilla con `Copy-Item .env.example .env`.
2. En `.env`, cambia `MYSQL_ROOT_PASSWORD` y `MYSQL_PASSWORD` por dos claves largas y distintas.
3. Desde esta carpeta ejecuta `docker compose up --build`.
4. Abre <http://localhost:8096> cuando ambos contenedores estén listos.
5. Revisa el estado con `docker compose ps` y los mensajes con `docker compose logs -f app`.
6. Detén el sistema con `docker compose down`. El volumen `datos-mysql` conserva la información.

No uses `docker compose down -v` si necesitas conservar los datos; esa opción borra el volumen de la base.

La aplicación se conecta a MySQL usando el usuario limitado `eventoitch_app`; la cuenta root queda para tareas administrativas y la comprobación de salud del contenedor.

## Configuración

- `MYSQL_ROOT_PASSWORD`: clave administrativa de MySQL, solo para el contenedor de base.
- `MYSQL_USER` y `MYSQL_PASSWORD`: usuario de aplicación y su clave.
- `EVENTOITCH_PUBLIC_URL`: dirección incluida en los pases QR. En una instalación pública debe ser el dominio con HTTPS.
- `EVENTOITCH_DATOSPRUEBA`: activa datos de demostración; dejar en `false` en una instalación pública.
- `EVENTOITCH_CUENTASINICIALES`: crea cuentas iniciales de demostración; dejar en `false` en una instalación pública.
- `EVENTOITCH_SEEDPASSWORD`: clave solo para cuentas/datos de demostración; configúrala en `.env` únicamente si activas alguna de esas opciones.

El archivo `.env` contiene valores locales y está excluido de Git y del contexto de construcción de Docker. Solo se comparte `.env.example`, que incluye instrucciones y valores ficticios.

## Ejecutar sin Docker

Define `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME` y `SPRING_DATASOURCE_PASSWORD` en el entorno de Windows con los datos de una cuenta MySQL local. La aplicación ya no incluye usuario ni contraseña predeterminados en `application.properties`. Después, ejecuta `iniciar-eventoitch.cmd` o el Maven Wrapper.

## Antes de publicarlo en Internet

Este Compose sirve para desarrollo y demostración. Antes de usar datos reales, configura secretos fuertes fuera del repositorio, apaga datos y cuentas de demostración (`EVENTOITCH_DATOSPRUEBA=false` y `EVENTOITCH_CUENTASINICIALES=false`), configura HTTPS y el dominio en `EVENTOITCH_PUBLIC_URL`, mantén la base sin puerto público, prepara respaldos y prueba su restauración. Revisa también cuentas iniciales, permisos y la configuración del proveedor donde se despliegue.

## Estructura principal

- `src/main/java`: controladores, servicios, entidades y configuración.
- `src/main/resources/templates`: páginas Thymeleaf.
- `src/main/resources/static`: estilos, imágenes y recursos estáticos.
- `src/test`: pruebas automatizadas existentes.
- `Dockerfile` y `docker-compose.yml`: configuración de contenedores.
- `docs/Documentacion_Final_EventoITCH.docx`: documentación del proyecto.
- `docs/Despliegue_Railway.md`: guía para publicar la aplicación y conectar MySQL en Railway.

