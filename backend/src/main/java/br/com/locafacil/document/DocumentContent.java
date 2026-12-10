package br.com.locafacil.document;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Bytes do arquivo, em {@code bytea}; só carregado para baixar (R-004b.7). */
@Entity
@Table(name = "document_contents")
class DocumentContent {

	@Id
	@Column(name = "document_id")
	private Long documentId;

	@Column(nullable = false)
	private byte[] content;

	protected DocumentContent() {
	}

	DocumentContent(Long documentId, byte[] content) {
		this.documentId = documentId;
		this.content = content;
	}

	byte[] getContent() {
		return content;
	}

}
