package br.com.locafacil.document;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.Arrays;

import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.locafacil.shared.BusinessException;

/**
 * Guarda arquivos no Postgres (spec 004b). Quem chama já verificou a posse da entidade a que o arquivo
 * pertence. Nome e conteúdo nunca vão para os logs (R-004b.10).
 */
@Service
public class DocumentService {

	/** 10 MB (R-004b.3); o mesmo valor de spring.servlet.multipart.max-file-size. */
	public static final int MAX_BYTES = 10 * 1024 * 1024;

	private static final byte[] PDF_MAGIC = "%PDF-".getBytes(StandardCharsets.US_ASCII);

	private final DocumentRepository documents;

	private final DocumentContentRepository contents;

	private final Clock clock;

	DocumentService(DocumentRepository documents, DocumentContentRepository contents, Clock clock) {
		this.documents = documents;
		this.contents = contents;
		this.clock = clock;
	}

	/** Valida e grava um PDF (R-004b.2 a R-004b.4). */
	@Transactional
	public Document storePdf(long ownerId, DocumentKind kind, @Nullable String filename, byte @Nullable [] content,
			String fallbackName) {
		if (content == null || content.length == 0) {
			throw new BusinessException(HttpStatus.BAD_REQUEST, "DOCUMENT_REQUIRED", "Escolha o arquivo do contrato.");
		}
		if (content.length > MAX_BYTES) {
			throw tooLarge();
		}
		if (content.length < PDF_MAGIC.length
				|| !Arrays.equals(content, 0, PDF_MAGIC.length, PDF_MAGIC, 0, PDF_MAGIC.length)) {
			throw new BusinessException(HttpStatus.BAD_REQUEST, "DOCUMENT_NOT_PDF", "O arquivo precisa ser um PDF.");
		}
		Document document = documents.save(new Document(ownerId, kind, Filenames.clean(filename, fallbackName),
				"application/pdf", content.length, clock.instant()));
		contents.save(new DocumentContent(document.getId(), content));
		return document;
	}

	@Transactional(readOnly = true)
	public byte[] content(Document document) {
		return contents.findById(document.getId()).orElseThrow().getContent();
	}

	/** O conteúdo vai junto ({@code on delete cascade}). */
	@Transactional
	public void delete(Document document) {
		documents.delete(document);
	}

	public static BusinessException tooLarge() {
		return new BusinessException(HttpStatus.PAYLOAD_TOO_LARGE, "DOCUMENT_TOO_LARGE",
				"O arquivo pode ter até 10 MB.");
	}

}
