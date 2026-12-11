[README.md](https://github.com/user-attachments/files/36246887/README.md)
# ProjectCine

Aplicación web para la gestión y venta de entradas de cine, con soporte para varias empresas (cadenas de cine). Los clientes ven la cartelera, eligen asientos en un mapa de la sala, agregan snacks y pagan. Los administradores gestionan películas, salas, funciones, snacks, usuarios y reportes de ventas.

- **Demo en línea:** https://projectcine.onrender.com
- **Repositorio:** https://github.com/fresh0942a-prog/ProjectCine

## Funcionalidades

- **Cartelera pública** por empresa (`/cartelera/{identificador}`) con detalle de películas y funciones.
- **Compra de entradas en 7 pasos:** cantidad, selección de asientos, reserva temporal, resumen, snacks, pago y comprobante.
- **Reserva temporal de asientos** por 10 minutos, con liberación automática de las reservas vencidas.
- **Pago simulado** con tarjeta o SINPE Móvil, con validación de formato.
- **Mis compras:** historial, comprobante y cancelación hasta 24 horas antes de la función.
- **Administración:** CRUD de películas (con póster en Firebase Storage), salas, funciones, snacks, usuarios y empresas.
- **Ventas y reportes:** filtros por fecha, película y estado; ingresos por entradas y snacks; películas más vendidas.
- **Multiempresa con roles:** `ADMIN_GENERAL`, `ADMIN` (limitado a su empresa) y `CLIENTE`.
- **Internacionalización:** español, inglés y portugués (`?lang=es|en|pt`).

## Tecnologías

| Capa | Tecnología |
|---|---|
| Backend | Java 21, Spring Boot 4.1.2 |
| Web | Spring Web MVC, Thymeleaf |
| Persistencia | Spring Data JPA (Hibernate), MySQL |
| Seguridad | Spring Security, BCrypt |
| Almacenamiento | Firebase Storage |
| Frontend | Bootstrap 5, Font Awesome (WebJars) |
| Utilidades | Lombok |

## Arquitectura

Arquitectura en capas MVC:

```
Navegador → Spring Security → Controller → Service → Repository → MySQL
                                   ↓
                         Template (Thymeleaf) → HTML
```

- **controller/**: recibe las peticiones HTTP, llama a los services y devuelve una vista o un redirect.
- **service/**: lógica de negocio y transacciones (`@Transactional`).
- **repository/**: interfaces `JpaRepository`; las consultas se derivan del nombre del método.
- **domain/**: entidades JPA, más `CompraSesion` (compra en curso, guardada en la sesión) y `DatosPago` (formulario de pago).
- **templates/**: vistas Thymeleaf organizadas por módulo, armadas con fragmentos reutilizables.

## Estructura

```
src/main/java/com/cine/cine/
├── CineApplication.java      # Arranque + @EnableScheduling
├── SecurityConfig.java       # Reglas de acceso por rol y login
├── ProjectConfig.java        # i18n y view controllers
├── StorageConfig.java        # Cliente de Firebase Storage
├── controller/
├── domain/
├── repository/
└── service/
src/main/resources/
├── templates/                # Vistas por módulo
├── static/js/
├── messages*.properties      # Textos es / en / pt
├── application.properties
└── cine.sql                  # Esquema y datos de prueba
```

## Modelo de datos

Tablas: `empresa`, `usuario`, `pelicula`, `sala`, `snack`, `funcion`, `venta`, `detalle_venta`, `reserva_temporal`.

- Una **empresa** tiene películas, salas, snacks y administradores.
- Una **función** une una película con una sala en una fecha y hora.
- Una **venta** tiene detalles: uno por asiento y uno por snack.
- `reserva_temporal` tiene `UNIQUE (id_funcion, asiento)` para evitar que dos clientes reserven el mismo asiento.

## Requisitos

- JDK 21
- Maven 3.9+
- MySQL 8
- Un proyecto de Firebase con Storage habilitado y una cuenta de servicio (JSON)

## Configuración

1. Crear la base de datos y cargar el esquema con los datos de prueba:

   ```bash
   mysql -u root -p < src/main/resources/cine.sql
   ```

2. Configurar `src/main/resources/application.properties`:

   ```properties
   server.port=8090
   spring.datasource.url=${DB_URL:jdbc:mysql://localhost:3306/cine}
   spring.datasource.username=${DB_USER:root}
   spring.datasource.password=${DB_PASSWORD:}
   spring.jpa.hibernate.ddl-auto=none

   firebase.bucket.name=${FIREBASE_BUCKET}
   firebase.storage.path=cine
   firebase.json.path=firebase
   firebase.json.file=${FIREBASE_JSON_FILE}
   ```

3. Colocar el JSON de la cuenta de servicio de Firebase en `src/main/resources/firebase/`. Este archivo **no** debe subirse al repositorio.

## Ejecución

```bash
git clone https://github.com/fresh0942a-prog/ProjectCine.git
cd ProjectCine
mvn spring-boot:run
```

La aplicación queda disponible en `http://localhost:8090`.

### Docker

```bash
docker build -t projectcine .
docker run -p 8090:8090 projectcine
```

## Usuarios de prueba

Todos los usuarios de `cine.sql` usan la contraseña `123`.

| Correo | Rol |
|---|---|
| admin@cineapp.com | ADMIN_GENERAL |
| luis@cine.com | ADMIN (Cine Central) |
| ana@correo.com | CLIENTE |

## Pago de prueba

El pago es simulado. Las tarjetas cuyo número termina en `0000` se rechazan; cualquier otro número válido de 16 dígitos se aprueba.

## Rutas principales

| Ruta | Acceso |
|---|---|
| `/`, `/cartelera/**`, `/registro` | Público |
| `/compra/**`, `/mis-compras/**` | Usuario autenticado |
| `/pelicula/**`, `/sala/**`, `/funcion/**`, `/snack/**`, `/usuario/**` | ADMIN, ADMIN_GENERAL |
| `/venta/**`, `/reporte/**` | ADMIN, ADMIN_GENERAL |
| `/empresa/**` | ADMIN_GENERAL |

## Estado del proyecto

Finalizado: fase final en producción.

## Integrantes

| Nombre | Correo |
|---|---|
| Luis Carlos Murillo | lmurillo10388@ufide.ac.cr |
| Emanuel Guzmán Díaz | eguzman60958@ufide.ac.cr |
| Mathiw Barquero Matarrita | mbarquero10207@ufide.ac.cr |
| Alexander Antonio Sanabria Martínez | asanabria90483@ufide.ac.cr |

**Institución:** Universidad Fidélitas
