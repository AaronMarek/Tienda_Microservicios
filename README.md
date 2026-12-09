# tienda-microservicios

Tienda online con arquitectura de microservicios en Java 17 y Spring Boot 3.2. Servicios de usuarios, productos y pedidos con autenticación JWT, API Gateway, Eureka y Docker Compose.

---

## Arquitectura

```mermaid
flowchart LR
    client([Cliente]) -->|HTTP + JWT| gateway[api-gateway :8080]
    gateway --> users[user-service :8081]
    gateway --> products[product-service :8082]
    gateway --> orders[order-service :8083]
    orders -.->|Feign| users
    orders -.->|Feign| products
    users --> dbu[(tienda_users)]
    products --> dbp[(tienda_products)]
    orders --> dbo[(tienda_orders)]
```

- Todas las peticiones entran por el **gateway**, que valida el token JWT antes de enrutarlas.
- Todos los servicios se registran en **eureka-server** (:8761) y el gateway los localiza por nombre.
- Cada microservicio tiene **su propia base de datos** y no comparten tablas. Los tres usan la misma instancia de PostgreSQL, pero con bases separadas.
- Cuando se crea un pedido, **order-service** consulta con Feign a user-service (¿existe el usuario?) y a product-service (¿existe el producto y hay stock?).

### Flujo de autenticación

1. El cliente llama a `POST /api/auth/register` o `POST /api/auth/login`. Estas rutas son públicas.
2. user-service comprueba las credenciales (contraseñas guardadas con BCrypt) y devuelve un token JWT con el email y el rol.
3. El cliente envía el token en cada petición: `Authorization: Bearer <token>`.
4. El gateway valida la firma y la caducidad. Si el token falta o no es válido, responde `401` sin que la petición llegue al microservicio.

## Microservicios

| Servicio        | Puerto | Descripción                                  |
|-----------------|--------|----------------------------------------------|
| eureka-server   | 8761   | Registro y descubrimiento de servicios       |
| api-gateway     | 8080   | Punto de entrada único, valida el JWT        |
| user-service    | 8081   | Usuarios, registro y login                   |
| product-service | 8082   | Catálogo de productos con paginación         |
| order-service   | 8083   | Pedidos (valida usuario, producto y stock)   |

## Tecnologías

- Java 17 y Spring Boot 3.2
- Spring Cloud (Gateway, Eureka, OpenFeign)
- Spring Data JPA y PostgreSQL 15
- Spring Security (BCrypt) y JWT (jjwt 0.12)
- springdoc-openapi (Swagger UI)
- JUnit 5, Mockito y H2 para los tests
- Docker y Docker Compose

---

## Cómo arrancar el proyecto

### Opción A: Docker Compose (recomendada)

Solo necesitas Docker Desktop. Desde la raíz del proyecto:

```bash
docker-compose up --build
```

La primera vez tarda varios minutos porque Maven descarga las dependencias dentro de los contenedores. Cuando termine, comprueba que los servicios aparecen registrados en Eureka:

```
http://localhost:8761
```

Otros comandos útiles:

```bash
# Arrancar en segundo plano
docker-compose up --build -d

# Ver los logs de un servicio
docker-compose logs -f user-service

# Parar todo
docker-compose down

# Parar y borrar también los datos de la base de datos
docker-compose down -v
```

| Contenedor      | Puerto | Descripción                                  |
|-----------------|--------|----------------------------------------------|
| tienda-postgres | 5432   | PostgreSQL con las 3 bases de datos          |
| tienda-eureka   | 8761   | Panel de Eureka                              |
| tienda-gateway  | 8080   | Entrada de todas las peticiones              |
| tienda-users    | 8081   | user-service                                 |
| tienda-products | 8082   | product-service (con 5 productos de ejemplo) |
| tienda-orders   | 8083   | order-service                                |

### Opción B: en local, servicio a servicio

Necesitas JDK 17 o superior, Maven 3.8 o superior y PostgreSQL 15 o superior.

**1. Crear las bases de datos**

```bash
psql -U postgres
```

```sql
CREATE USER tienda WITH PASSWORD 'tienda123';
CREATE DATABASE tienda_users    OWNER tienda;
CREATE DATABASE tienda_products OWNER tienda;
CREATE DATABASE tienda_orders   OWNER tienda;
```

**2. Arrancar los servicios en este orden**

Cada uno en su propia terminal. Espera a que cada servicio muestre `Started` antes de lanzar el siguiente grupo.

```bash
# 1. Eureka
cd eureka-server
mvn spring-boot:run

# 2. Gateway
cd api-gateway
mvn spring-boot:run

# 3. Los tres microservicios (el orden entre ellos da igual)
cd user-service
mvn spring-boot:run

cd product-service
mvn spring-boot:run

cd order-service
mvn spring-boot:run
```

Con IntelliJ puedes arrancar cada `*Application.java` con el botón verde, en el mismo orden.

---

## Documentación de la API (Swagger)

Cada microservicio publica su documentación interactiva:

| Servicio        | Swagger UI                              | Especificación OpenAPI               |
|-----------------|-----------------------------------------|--------------------------------------|
| user-service    | http://localhost:8081/swagger-ui.html   | http://localhost:8081/v3/api-docs    |
| product-service | http://localhost:8082/swagger-ui.html   | http://localhost:8082/v3/api-docs    |
| order-service   | http://localhost:8083/swagger-ui.html   | http://localhost:8083/v3/api-docs    |

Swagger llama directamente al servicio, sin pasar por el gateway, así que no hace falta token para probar desde ahí.

---

## API

Todas las peticiones van al gateway (`http://localhost:8080`). Solo `/api/auth/**` es público. El resto necesita la cabecera:

```
Authorization: Bearer <token>
```

### Autenticación

| Método | Ruta                | Descripción                          |
|--------|---------------------|--------------------------------------|
| POST   | /api/auth/register  | Crea un usuario y devuelve el token  |
| POST   | /api/auth/login     | Valida credenciales y devuelve token |

### Usuarios

| Método | Ruta             | Descripción           |
|--------|------------------|-----------------------|
| GET    | /api/users       | Lista de usuarios     |
| GET    | /api/users/{id}  | Detalle de un usuario |
| POST   | /api/users       | Crear usuario         |
| PUT    | /api/users/{id}  | Actualizar usuario    |
| DELETE | /api/users/{id}  | Eliminar usuario      |

### Productos

| Método | Ruta                | Descripción                                                                                                  |
|--------|---------------------|--------------------------------------------------------------------------------------------------------------|
| GET    | /api/products       | Listado paginado. Filtros opcionales: `categoria`, `nombre`. Paginación: `page`, `size` (máx. 50), `sort`    |
| GET    | /api/products/{id}  | Detalle de un producto                                                                                       |
| POST   | /api/products       | Crear producto                                                                                               |
| PUT    | /api/products/{id}  | Actualizar producto                                                                                          |
| DELETE | /api/products/{id}  | Eliminar producto                                                                                            |

Solo se puede ordenar por `id`, `nombre`, `precio`, `stock` o `categoria`.

### Pedidos

| Método | Ruta                                  | Descripción                                          |
|--------|---------------------------------------|------------------------------------------------------|
| POST   | /api/orders                           | Crear pedido                                         |
| GET    | /api/orders/{id}                      | Detalle de un pedido                                 |
| GET    | /api/orders/usuario/{idUsuario}       | Pedidos de un usuario                                |
| PATCH  | /api/orders/{id}/estado?estado=PAGADO | Cambiar estado (CREADO, PAGADO, ENVIADO, CANCELADO)  |

Un pedido en estado `CANCELADO` no se puede modificar.

### Formato de los errores

Todos los servicios responden a los errores con el mismo formato:

```json
{
  "status": 404,
  "mensaje": "Producto no encontrado: 99",
  "timestamp": "2026-12-09T10:15:30.123"
}
```

| Código | Cuándo                                                            |
|--------|-------------------------------------------------------------------|
| 400    | Datos inválidos, JSON mal formado o parámetro con formato erróneo |
| 401    | Token ausente o inválido (gateway) o credenciales incorrectas     |
| 404    | El recurso no existe                                              |
| 409    | Conflicto: email repetido, stock insuficiente o pedido cancelado  |
| 503    | Un servicio del que depende no responde                           |

---

## Ejemplos de uso

Los ejemplos usan `curl` (Git Bash, Linux o macOS). En PowerShell, `curl` es un alias de otro comando: usa `curl.exe` o Postman.

**1. Registrar un usuario**

```bash
curl -X POST http://localhost:8080/api/auth/register \
  -H "Content-Type: application/json" \
  -d '{"nombre":"Aaron","email":"aaron@tienda.com","password":"123456"}'
```

**2. Hacer login y copiar el token**

```bash
curl -X POST http://localhost:8080/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"email":"aaron@tienda.com","password":"123456"}'
```

**3. Consultar el id del usuario**

```bash
curl http://localhost:8080/api/users \
  -H "Authorization: Bearer <token>"
```

**4. Listar productos filtrando y ordenando**

```bash
curl "http://localhost:8080/api/products?categoria=perifericos&sort=precio,desc&size=5" \
  -H "Authorization: Bearer <token>"
```

Respuesta:

```json
{
  "content": [
    { "id": 4, "nombre": "Teclado mecanico Keychron K2", "precio": 119.99 }
  ],
  "page": 0,
  "size": 5,
  "totalElements": 2,
  "totalPages": 1
}
```

**5. Crear un pedido** (con el id del usuario y de un producto existente)

```bash
curl -X POST http://localhost:8080/api/orders \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer <token>" \
  -d '{"idUsuario":1,"lineas":[{"idProducto":1,"cantidad":2}]}'
```

**6. Cambiar el estado del pedido**

```bash
curl -X PATCH "http://localhost:8080/api/orders/1/estado?estado=PAGADO" \
  -H "Authorization: Bearer <token>"
```

Sin token, el gateway responde `401 Unauthorized` sin que la petición llegue al microservicio.

---

## Tests

Cada servicio se prueba por separado. No necesitan PostgreSQL ni Eureka levantados.

```bash
cd user-service
mvn test

cd ../product-service
mvn test

cd ../order-service
mvn test
```

- Tests unitarios con JUnit 5 y Mockito en los tres servicios.
- Test de integración en user-service (registro y login) con H2 en memoria y perfil `test`.

---

## Estructura del repositorio

```
tienda-microservicios/
├── docker/
│   └── init.sql              # crea tienda_products y tienda_orders
├── eureka-server/
├── api-gateway/
├── user-service/
├── product-service/
├── order-service/
├── docker-compose.yml
└── README.md
```

Cada servicio sigue la misma organización en capas: `controller`, `service`, `repository`, `entity`, `dto` y `exception`.

## Decisiones de diseño

- **Una base de datos por servicio.** Un servicio nunca lee las tablas de otro. Si order-service necesita un dato de otro servicio, se lo pide por HTTP.
- **El precio se guarda en la línea del pedido.** Si el producto cambia de precio, los pedidos antiguos conservan el que pagó el cliente.
- **El gateway es el único que valida el JWT.** Los microservicios no repiten esa comprobación.
- **Errores con excepciones propias.** Cada tipo de error tiene su excepción y un único `GlobalExceptionHandler` por servicio los convierte en respuestas HTTP.
- **Datos de ejemplo idempotentes.** `data.sql` usa `WHERE NOT EXISTS` para no duplicar productos al reiniciar.

## Limitaciones conocidas y siguientes pasos

- **El stock no se descuenta al crear un pedido.** Solo se comprueba que haya suficiente. Una opción es un endpoint de descuento en product-service o un evento de "pedido creado" con RabbitMQ o Kafka.
- **El `idUsuario` de un pedido llega en el cuerpo de la petición.** Cualquier usuario autenticado podría crear pedidos a nombre de otro. Lo correcto sería que el gateway reenviase la identidad del token y order-service la usara.
- **El rol (USER/ADMIN) viaja en el token pero todavía no restringe ningún endpoint.**
- **Secretos en los ficheros de configuración.** El secreto JWT y las contraseñas de la base de datos están en `application.yml` y `docker-compose.yml` solo para desarrollo. En un entorno real irían en variables de entorno o en un gestor de secretos.
- **`ddl-auto: update`** deja que Hibernate cree las tablas. Es cómodo en desarrollo, pero en producción se usaría una herramienta de migraciones como Flyway.
- **Los puertos de los microservicios están publicados** para poder usar Swagger. En producción solo debería ser accesible el gateway.

## Estado del proyecto

- [x] Fase 1: estructura base, Eureka, Gateway y entidades
- [x] Fase 2: endpoints REST y creación de pedidos con validación
- [x] Fase 3: registro, login y JWT
- [x] Fase 4: PostgreSQL, datos de ejemplo y Docker Compose
- [x] Fase 5: tests unitarios, test de integración y refactorización
- [x] Fase 6: documentación con Swagger y README final