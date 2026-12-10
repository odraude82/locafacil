package br.com.locafacil.document;

import org.springframework.data.jpa.repository.JpaRepository;

/** Sempre a partir de uma entidade de negócio já verificada por ownerId (ex.: o contrato). */
interface DocumentRepository extends JpaRepository<Document, Long> {

}
