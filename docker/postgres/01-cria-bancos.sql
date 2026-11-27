-- Database per service: um banco e um usuário por serviço.
-- Cada usuário só consegue conectar no próprio banco; nenhum serviço lê a tabela do outro.
-- Senhas apenas para ambiente local.

CREATE USER order_user WITH PASSWORD 'order_pass';
CREATE DATABASE orders_db OWNER order_user;
REVOKE CONNECT ON DATABASE orders_db FROM PUBLIC;
GRANT CONNECT ON DATABASE orders_db TO order_user;

CREATE USER inventory_user WITH PASSWORD 'inventory_pass';
CREATE DATABASE inventory_db OWNER inventory_user;
REVOKE CONNECT ON DATABASE inventory_db FROM PUBLIC;
GRANT CONNECT ON DATABASE inventory_db TO inventory_user;

CREATE USER payment_user WITH PASSWORD 'payment_pass';
CREATE DATABASE payment_db OWNER payment_user;
REVOKE CONNECT ON DATABASE payment_db FROM PUBLIC;
GRANT CONNECT ON DATABASE payment_db TO payment_user;
