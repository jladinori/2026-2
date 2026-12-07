-- Esquema generado por el analizador educativo.
-- Dialecto: PostgreSQL. Revisar antes de ejecutar en produccion.

BEGIN;

CREATE TABLE "DetallePedido" (
    "pedido_id" INTEGER NOT NULL,
    "producto_id" INTEGER NOT NULL,
    "cantidad" INTEGER NOT NULL,
    "precio_unitario" NUMERIC NOT NULL,
    PRIMARY KEY ("pedido_id", "producto_id")
);

CREATE TABLE "Cliente" (
    "id" INTEGER NOT NULL,
    "nombre" TEXT NOT NULL,
    "correo" TEXT NOT NULL UNIQUE,
    "telefono" TEXT,
    "pedido_preferido_id" INTEGER,
    PRIMARY KEY ("id")
);

CREATE TABLE "PerfilCliente" (
    "cliente_id" INTEGER NOT NULL,
    "biografia" TEXT,
    "sitio_web" TEXT UNIQUE,
    PRIMARY KEY ("cliente_id")
);

CREATE TABLE "DevolucionDetalle" (
    "id" INTEGER NOT NULL,
    "pedido_id" INTEGER NOT NULL,
    "producto_id" INTEGER NOT NULL,
    "motivo" TEXT NOT NULL,
    PRIMARY KEY ("id")
);

CREATE TABLE "Categoria" (
    "id" INTEGER NOT NULL,
    "nombre" TEXT NOT NULL UNIQUE,
    "descripcion" TEXT,
    PRIMARY KEY ("id")
);

CREATE TABLE "Pedido" (
    "id" INTEGER NOT NULL,
    "cliente_id" INTEGER NOT NULL,
    "fecha_pedido" DATE NOT NULL,
    "estado" TEXT NOT NULL,
    "total" NUMERIC NOT NULL,
    PRIMARY KEY ("id")
);

CREATE TABLE "Producto" (
    "id" INTEGER NOT NULL,
    "categoria_id" INTEGER,
    "sku" TEXT NOT NULL UNIQUE,
    "nombre" TEXT NOT NULL,
    "precio" NUMERIC NOT NULL,
    "existencias" INTEGER NOT NULL,
    PRIMARY KEY ("id")
);

ALTER TABLE "DetallePedido"
    ADD CONSTRAINT "fk_1" FOREIGN KEY ("pedido_id") REFERENCES "Pedido" ("id");

ALTER TABLE "DetallePedido"
    ADD CONSTRAINT "fk_2" FOREIGN KEY ("producto_id") REFERENCES "Producto" ("id");

ALTER TABLE "Cliente"
    ADD CONSTRAINT "fk_3" FOREIGN KEY ("pedido_preferido_id") REFERENCES "Pedido" ("id");

ALTER TABLE "PerfilCliente"
    ADD CONSTRAINT "fk_4" FOREIGN KEY ("cliente_id") REFERENCES "Cliente" ("id");

ALTER TABLE "DevolucionDetalle"
    ADD CONSTRAINT "fk_5" FOREIGN KEY ("pedido_id", "producto_id") REFERENCES "DetallePedido" ("pedido_id", "producto_id");

ALTER TABLE "Pedido"
    ADD CONSTRAINT "fk_6" FOREIGN KEY ("cliente_id") REFERENCES "Cliente" ("id");

ALTER TABLE "Producto"
    ADD CONSTRAINT "fk_7" FOREIGN KEY ("categoria_id") REFERENCES "Categoria" ("id");

COMMIT;
