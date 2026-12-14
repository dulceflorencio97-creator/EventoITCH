# Preparar EventoITCH para Railway

Esta guía describe cómo publicar el proyecto desde el repositorio privado `dulceflorencio97-creator/EventoITCH`. La aplicación usa Java 17, Spring Boot, Docker y MySQL. El archivo `Dockerfile` está en la raíz, y la aplicación ya escucha en el puerto `PORT` que Railway proporciona.

## Servicios que necesita el proyecto

Dentro de un mismo proyecto y ambiente de Railway se necesitan dos servicios:

1. **EventoITCH**, conectado al repositorio de GitHub y a la rama `main`.
2. **MySQL**, creado con la plantilla de base de datos de Railway.

La base de datos debe permanecer en la red privada de Railway. No habilites un proxy TCP público para MySQL: el sitio web solo necesita acceso HTTP/HTTPS a la aplicación.

## Pasos de configuración

1. En el espacio de trabajo autorizado, crea un proyecto nuevo y selecciona la opción para desplegar desde GitHub. Conecta el repositorio privado `dulceflorencio97-creator/EventoITCH`, elige la rama `main` y permite que Railway use el `Dockerfile` de la carpeta raíz.
2. Desde el mismo proyecto, agrega **New → Database → MySQL**. Conserva el nombre de servicio `MySQL` para que funcionen las referencias de variables de este documento. Mantén la aplicación y MySQL en el mismo proyecto y ambiente.
3. En las variables del servicio EventoITCH configura las siguientes referencias. Railway reemplaza `${{MySQL.VARIABLE}}` con los valores privados del servicio de base de datos.

| Variable de EventoITCH | Valor |
| --- | --- |
| `SPRING_DATASOURCE_URL` | `jdbc:mysql://${{MySQL.MYSQLHOST}}:${{MySQL.MYSQLPORT}}/${{MySQL.MYSQLDATABASE}}?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=America/Mexico_City` |
| `SPRING_DATASOURCE_USERNAME` | `${{MySQL.MYSQLUSER}}` |
| `SPRING_DATASOURCE_PASSWORD` | `${{MySQL.MYSQLPASSWORD}}` |
| `EVENTOITCH_DATOSPRUEBA` | `false` |
| `EVENTOITCH_CUENTASINICIALES` | `false` |
| `EVENTOITCH_PUBLIC_URL` | `https://${{RAILWAY_PUBLIC_DOMAIN}}` |

No agregues `MYSQL_ROOT_PASSWORD`, `MYSQL_PASSWORD` ni el archivo `.env` local a GitHub. Railway entrega las variables de MySQL al servicio de la aplicación mediante las referencias anteriores. Tampoco hace falta configurar manualmente `SERVER_PORT`: Spring Boot lee `PORT` al arrancar.

4. En **Settings → Networking**, genera un dominio público para EventoITCH. Railway proporciona HTTPS para ese dominio; `RAILWAY_PUBLIC_DOMAIN` permite que el mismo dominio se use en los enlaces QR.
5. Despliega y revisa los registros del servicio. Confirma que la aplicación inició, que conectó con MySQL y que la pantalla de inicio abre en el dominio generado. Mantén los datos y las cuentas de demostración desactivados.

## Costos y almacenamiento

Antes de desplegar, revisa el plan y el uso de la cuenta que se va a utilizar. Según la documentación de Railway consultada el 13 de diciembre de 2026, su plan gratuito incluye un límite mensual de uso de recursos; los servicios de contenedor pueden dormir al quedar inactivos y detenerse al agotarse ese límite. Para MySQL, revisa el volumen asignado y prepara respaldos antes de guardar información real. Los límites del plan y las condiciones de las pruebas pueden cambiar.

Railway publica las condiciones actuales en [Free Plan](https://docs.railway.com/pricing/free-plan), las variables de MySQL en [MySQL](https://docs.railway.com/databases/mysql) y el puerto que debe escuchar la aplicación en [Application Failed to Respond](https://docs.railway.com/networking/troubleshooting/application-failed-to-respond).

Para una demostración escolar, no cargues información personal real de alumnos. Antes de usar datos reales se deben revisar permisos, contraseñas, respaldos y reglas institucionales de privacidad.
