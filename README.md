# LojaCarro — Sistema de Gerenciamento de Loja de Veículos

Sistema web distribuído para gerenciamento de catálogo de veículos, autenticação com JWT, agendamento de test drives e auditoria de operações via RabbitMQ.

## Tecnologias Utilizadas
* **Backend:** Java 17, Spring Boot 3.3.5, Spring Data JPA, Spring Security + Auth0 JWT, Spring AMQP (RabbitMQ), SpringDoc OpenAPI (Swagger)
* **Frontend:** HTML5, CSS3, JavaScript (Jest + jsdom para testes automatizados)
* **Banco de Dados:** MySQL
* **Testes Backend:** JUnit 5, Mockito, Spring Boot Test + MockMvc, H2
* **Versionamento e Deploy:** Git, GitHub e AWS EC2

## Arquitetura da Aplicação
O sistema é dividido em três partes principais:
1. **`LojaCarro` (porta `8081`):** gerencia veículos (CRUD, exclusão lógica, filtros, upload de imagens em `imagens/`), agendamentos de test drive e publica eventos de auditoria no RabbitMQ.
2. **`api-usuarios` (porta `8082`):** gerencia usuários, autenticação JWT (`BCrypt`), controle de acesso por perfil (`ADMINISTRADOR`, `VENDEDOR`, `CLIENTE`) e consome logs de auditoria (`GET /logs`).
3. **Frontend (`index.html`, `app.js`, `style.css`):** interface web responsiva que consome as APIs em `8081` e `8082`.

## Configuração do Banco de Dados e Propriedades
* Banco: `marcelo` (criado via `database.sql` ou automaticamente com `createDatabaseIfNotExist=true`).
* Credenciais configuradas nas aplicações: usuário `aluno` e senha `12345` na porta `3306`.
* RabbitMQ: host `localhost`, porta `5672`, usuário `aluno`, senha `12345`, fila `fila_log_marcelo`.
* Chave JWT (`api.security.token.secret`) e `spring.profiles.active=prod` configurados nos arquivos `application.properties`.

## Como Executar

### Pré-requisitos
* JDK 17 e Maven
* MySQL e RabbitMQ em execução
* Python 3 (para o frontend)
* (apenas para testes) Node.js e npm (apenas para testes)

### Backends (`LojaCarro` e `api-usuarios`)
1. Certifique-se de que o MySQL e o RabbitMQ estejam em execução.
2. Gere os pacotes `.jar` com Maven (`mvn clean package`).
3. Abra o terminal e execute as aplicações a partir da pasta `target/`:
   * `java -jar LojaCarro-0.0.1-SNAPSHOT.jar`
   * `java -jar api-usuarios-0.0.1-SNAPSHOT.jar`
4. Documentação Swagger/OpenAPI disponível em `/swagger-ui.html` (ou `/swagger-ui/index.html`) em cada serviço.

### Frontend
1. Abra o terminal na pasta do frontend e inicie o servidor HTTP com Python:
   * `python -m http.server 5500`
2. Acesse `http://localhost:5500` no navegador (ou o endereço da aplicação na AWS).
3. Para rodar os testes com Jest, execute `npm install` e depois `npm test`.

### Testes Backend
Execute via IntelliJ IDEA (com cobertura) ou Maven (`mvn test`).

## Publicação e Credenciais de Demonstração
* **Endereço publicado (AWS):** `http://<IP_OU_DOMINIO_AWS>` (APIs nas portas `8081` e `8082`)
* **Administrador padrão (criado na inicialização da `api-usuarios`):**
  * **E-mail:** `admin@lojacarro.com`
  * **Senha:** `admin123`
* **Cliente:** pode ser criado pela tela **Criar Conta** no frontend ou cadastrado pelo administrador.
