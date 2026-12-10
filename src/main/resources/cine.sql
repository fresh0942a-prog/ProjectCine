DROP database if exists cine;
CREATE database cine;

CREATE user if not exists 'usuario_cine' identified by 'la_Clave';
Grant ALL privileges on cine.* to 'usuario_cine';

use cine;

Create table empresa (id_empresa INT auto_increment Primary Key, nombre varchar(100), identificador Varchar(50) unique, ubicacion varchar(100), activo boolean);
create table usuario (id_usuario int auto_increment primary key, nombre varchar(100), correo varchar(100) unique, contrasena varchar(100), rol varchar(20),
 activo boolean, id_empresa int,
  foreign key (id_empresa) references empresa(id_empresa));
create table pelicula (id_pelicula Int auto_increment primary key, titulo varchar(100), sinopsis text, genero varchar(30), clasificacion varchar(10),
duracion int, ruta_imagen varchar(1024), activo boolean, id_empresa int,
  foreign key (id_empresa) references empresa(id_empresa));
create table sala (id_sala int auto_increment primary key, nombre varchar(50), filas int, asientos_por_fila int, activo boolean, id_empresa int,
  foreign key (id_empresa) references empresa(id_empresa));
create table funcion (id_funcion int auto_increment primary key, fecha_hora datetime, precio double, id_pelicula Int, id_sala int,
  foreign key (id_pelicula) references pelicula(id_pelicula), foreign key (id_sala) references sala(id_sala));
create table snack (id_snack int auto_increment primary key, nombre varchar(100), descripcion varchar(255),
precio double, ruta_imagen varchar(1024), activo boolean, id_empresa int,
  foreign key (id_empresa) references empresa(id_empresa));
create table venta (id_venta int auto_increment primary key, fecha datetime, total_entradas double, total_snacks double, total double,
estado varchar(20), metodo_pago varchar(20), referencia_pago varchar(10), codigo_comprobante varchar(20) unique, asientos varchar(200),
id_usuario int, id_funcion int,
  foreign key (id_usuario) references usuario(id_usuario), foreign key (id_funcion) references funcion(id_funcion));
create table detalle_venta (id_detalle_venta int auto_increment primary key, id_venta int, fecha datetime, asiento varchar(5),
cantidad int, precio double, id_usuario int, id_funcion int, id_snack int,
  unique (id_funcion, asiento),
  foreign key (id_venta) references venta(id_venta),
  foreign key (id_usuario) references usuario(id_usuario), foreign key (id_funcion) references funcion(id_funcion), foreign key (id_snack) references snack(id_snack));
create table reserva_temporal (id_reserva int auto_increment primary key, asiento varchar(5), vence datetime, id_usuario int, id_funcion int,
  unique (id_funcion, asiento),
  foreign key (id_usuario) references usuario(id_usuario), foreign key (id_funcion) references funcion(id_funcion));


#datos de prueba

insert into empresa (nombre, identificador, ubicacion, activo) values
('Cine Central', 'cine-central', 'San José', true),
('Cines del Este', 'cines-del-este', 'Cartago', true),
('Cine Plaza Norte', 'plaza-norte', 'Heredia', true);

#la clave de todos es 123 (guardada con BCrypt)
insert into usuario (nombre, correo, contrasena, rol, activo, id_empresa) values
('Administrador general', 'admin@cineapp.com', '$2a$10$/ZXpOoRUpE8rpnBj5Clsf.ZtX7o2HVn723SSALuLa046La722of8u', 'ADMIN_GENERAL', true, null),
('Luis Rojas', 'luis@cine.com', '$2a$10$/ZXpOoRUpE8rpnBj5Clsf.ZtX7o2HVn723SSALuLa046La722of8u', 'ADMIN', true, 1),
('Sofía Castro', 'sofia@cine.com', '$2a$10$/ZXpOoRUpE8rpnBj5Clsf.ZtX7o2HVn723SSALuLa046La722of8u', 'ADMIN', true, 2),
('Diego Herrera', 'diego@cine.com', '$2a$10$/ZXpOoRUpE8rpnBj5Clsf.ZtX7o2HVn723SSALuLa046La722of8u', 'ADMIN', true, 3),
('Ana Mora', 'ana@correo.com', '$2a$10$/ZXpOoRUpE8rpnBj5Clsf.ZtX7o2HVn723SSALuLa046La722of8u', 'CLIENTE', true, null),
('José Solís', 'jose@correo.com', '$2a$10$/ZXpOoRUpE8rpnBj5Clsf.ZtX7o2HVn723SSALuLa046La722of8u', 'CLIENTE', true, null);

insert into pelicula (titulo, sinopsis, genero, clasificacion, duracion, activo, id_empresa) values
('Jurassic Park', 'Un grupo de científicos visita un parque temático con dinosaurios.', 'Aventura', 'TP+12', 127, true, 1),
('Mi Pobre Angelito', 'Un niño se queda solo en casa y debe defenderla de dos ladrones.', 'Comedia', 'TP', 103, true, 1),
('Shrek 2', 'Shrek y Fiona viajan a conocer a los padres de ella.', 'Animación', 'TP', 93, true, 1),
('Jurassic Park', 'Un grupo de científicos visita un parque temático con dinosaurios.', 'Aventura', 'TP+12', 127, true, 2),
('Mi Pobre Angelito', 'Un niño se queda solo en casa y debe defenderla de dos ladrones.', 'Comedia', 'TP', 103, true, 3);

insert into sala (nombre, filas, asientos_por_fila, activo, id_empresa) values
('Sala 1', 5, 6, true, 1),
('Sala 2', 5, 6, true, 1),
('Sala 1', 5, 6, true, 2),
('Sala 1', 5, 6, true, 3);

#la funcion 3 ya paso
insert into funcion (fecha_hora, precio, id_pelicula, id_sala) values
(curdate() + interval 1 day + interval 16 hour, 3500, 1, 2),
(curdate() + interval 1 day + interval 19 hour, 3000, 2, 1),
(curdate() - interval 3 day + interval 21 hour, 3000, 3, 2),
(curdate() + interval 1 day + interval 18 hour, 3200, 4, 3),
(curdate() + interval 1 day + interval 19 hour, 3000, 5, 4);

insert into snack (nombre, descripcion, precio, activo, id_empresa) values
('Palomitas grandes', 'Con mantequilla', 3000, true, 1),
('Refresco mediano', 'Vaso de 500 ml', 1500, true, 1),
('Palomitas grandes', 'Con mantequilla', 2800, true, 2),
('Combo nachos', 'Nachos y refresco', 4300, true, 3);

#una venta de cada estado: 1, 2 y 5 pagadas, 3 cancelada y 4 rechazada
insert into venta (fecha, total_entradas, total_snacks, total, estado, metodo_pago, referencia_pago, codigo_comprobante, asientos, id_usuario, id_funcion) values
(now(), 7000, 3000, 10000, 'PAGADA', 'TARJETA', '4242', 'CMP-000001', 'B3, B4', 5, 1),
(now() - interval 4 day, 3000, 0, 3000, 'PAGADA', 'SINPE', '5678', 'CMP-000002', 'C5', 6, 3),
(now() - interval 1 day, 6000, 0, 6000, 'CANCELADA', 'TARJETA', '1111', 'CMP-000003', 'A1, A2', 5, 2),
(now() - interval 2 hour, 3200, 0, 3200, 'RECHAZADA', 'TARJETA', '0000', null, 'D1', 6, 4),
(now() - interval 1 hour, 3200, 5600, 8800, 'PAGADA', 'SINPE', '4321', 'CMP-000005', 'D1', 6, 4);

#una fila por asiento (con asiento) y una por snack (con id_snack); la venta cancelada ya no tiene asientos
insert into detalle_venta (id_venta, fecha, asiento, cantidad, precio, id_usuario, id_funcion, id_snack) values
(1, now(), 'B3', 1, 3500, 5, 1, null),
(1, now(), 'B4', 1, 3500, 5, 1, null),
(1, now(), null, 1, 3000, 5, 1, 1),
(2, now() - interval 4 day, 'C5', 1, 3000, 6, 3, null),
(3, now() - interval 1 day, null, 1, 3000, 5, 2, null),
(3, now() - interval 1 day, null, 1, 3000, 5, 2, null),
(5, now() - interval 1 hour, 'D1', 1, 3200, 6, 4, null),
(5, now() - interval 1 hour, null, 2, 2800, 6, 4, 3);