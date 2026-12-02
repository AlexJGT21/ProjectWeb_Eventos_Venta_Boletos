# Konticket — Plataforma de Venta de Boletos para Eventos

Aplicación web para publicar eventos locales y vender boletos en línea. Los organizadores
crean eventos con sus tipos de boleto y consultan métricas de venta; los asistentes exploran
el catálogo y compran sus boletos.

## Tecnologías

- Java 25
- Spring Boot 4 (Spring MVC, Spring Data JPA, Spring Security)
- Thymeleaf
- MySQL 8
- Lombok
- Maven

## Requisitos

- JDK 25
- MySQL 8 en ejecución en `localhost:3306`

## Configuración

El usuario y la contraseña de MySQL se leen de las variables de entorno `DB_USER` y `DB_PASSWORD`
(ver `src/main/resources/application.properties`). Si no existen, se usan `root` / `123`.

Para usar tus propias credenciales sin modificar el archivo:

- **IntelliJ IDEA:** *Run → Edit Configurations… → Environment variables* y agrega
  `DB_USER=root;DB_PASSWORD=tu_contraseña`.
- **Terminal (Linux / macOS / Git Bash):** `DB_PASSWORD=tu_contraseña ./mvnw spring-boot:run`
- **PowerShell:** `$env:DB_PASSWORD="tu_contraseña"; .\mvnw.cmd spring-boot:run`

No subas tus credenciales personales al repositorio.
La base `konticket_db` y sus tablas se crean automáticamente al iniciar la aplicación.

## Ejecución

```bash
# Linux / macOS / Git Bash
./mvnw spring-boot:run

# Windows (CMD o PowerShell)
mvnw.cmd spring-boot:run
```

La aplicación queda disponible en http://localhost:8080

Al iniciar se crean estos usuarios (todos entran por `/user-login` y cada uno llega a su panel según su rol):

| Rol           | Correo                     | Contraseña     |
|---------------|----------------------------|----------------|
| Administrador | `admin@konticket.mx`       | `Admin12345`   |
| Organizador   | `organizador@konticket.mx` | `Konticket123` |

Los asistentes (compradores) crean su cuenta en `/registro`. Las contraseñas de administradores,
organizadores y asistentes se guardan cifradas con BCrypt.

### Datos de prueba

- `config/EventosIniciales.java` crea 7 eventos de ejemplo para el organizador por defecto
  (`konticket.eventos-prueba=true`).
- `config/DatosPrueba.java` (de la rama de administración) crea otros 6 eventos con compras repartidas
  en los últimos 30 días, pero solo si la base no tiene ningún evento. Está apagado
  (`konticket.datos-prueba=false`); para usarlo pon `konticket.eventos-prueba=false` y
  `konticket.datos-prueba=true` con la base vacía.

## Pantallas principales

| Ruta                          | Descripción                                                        |
|-------------------------------|--------------------------------------------------------------------|
| `/`                           | Catálogo de eventos                                                |
| `/venta-boletos?id={id}`      | Selección y compra de boletos                                      |
| `/user-login`                 | Inicio de sesión (administradores, organizadores y asistentes)     |
| `/registro`                   | Registro de cuenta de asistente                                    |
| `/mis-boletos`                | Boletos del asistente (o búsqueda por correo y código de pedido)   |
| `/organizador/panel`          | Panel del organizador con métricas e inventario                    |
| `/organizador/evento/nuevo`   | Formulario para crear eventos                                      |
| `/organizador/perfil`         | Perfil del organizador (datos y contraseña)                        |
| `/admin/dashboard`            | Panel de administración (rol ADMIN)                                |
| `/admin/organizadores`        | Alta y baja de organizadores (rol ADMIN)                           |
| `/admin/eventos`              | Control y cancelación de eventos (rol ADMIN)                       |

## Estructura del proyecto

```
src/main/java/com/example/Proyecto_Eventos_Venta_Boletos/
├── config/        Configuración (seguridad, usuarios iniciales y datos de prueba)
├── controller/    Controladores web
├── dto/           Objetos para métricas e inventario del panel
├── EstadosENUM/   Enumeraciones de estados y tipos
├── model/         Entidades JPA
├── repository/    Repositorios Spring Data
├── service/       Lógica de negocio
└── util/          Utilerías (plantilla del mapa del recinto, generador de QR)
src/main/resources/
├── static/css/    Hojas de estilo
└── templates/     Vistas Thymeleaf (admin/ contiene las vistas de administración)
```
