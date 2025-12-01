# Feira Agrícola — CRUD + API (exemplo)

Este repositório contém exemplo mínimo para o Trabalho Final de "Técnicas Avançadas de Programação": uma API REST em Java (Spring Boot) e interfaces Web (HTML + JS) para CRUD.

Funcionalidades incluídas:
- API REST para Produto (/api/products) — exemplo visto em aula.
- API REST para Feirante (/api/vendors) — exemplo de classe escolhida pelo aluno (substitua por outra se preferir).
- Páginas estáticas em src/main/resources/static:
  - product.html — interface CRUD para Produto
  - vendor.html — interface CRUD para Feirante
- Banco em memória H2 para testes.

Como rodar:
1. Requisitos: Java 17+, Maven.
2. Build e run:
   - mvn clean package
   - java -jar target/feira-0.0.1-SNAPSHOT.jar
3. Abra no browser:
   - http://localhost:8080/product.html
   - http://localhost:8080/vendor.html
4. H2 Console: http://localhost:8080/h2-console
   - JDBC URL: jdbc:h2:mem:testdb
   - usuário: sa, senha: (vazia)

Observações:
- Os exemplos usam fetch() no frontend para chamar a API REST.
- A entidade "Feirante" é só um exemplo; posso adaptar para qualquer outra classe que você tiver implementado.
- Se quiser que eu faça commit direto no seu repositório SH1N1G4M1-L/Geral, confirme e informe em qual branch criar (ou uso main).

Pra entrega/prova (01/12):
- Prepare duas telas rodando localmente: product.html e vendor.html.
- Tenha alguns registros de exemplo para demonstrar listagem, criação, edição e exclusão.
