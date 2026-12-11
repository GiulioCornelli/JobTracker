package jobtracker.core.documents;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Component;

import jobtracker.core.identity.ActorDirectory;
import jobtracker.core.identity.ActorDirectory.Info;

@Component
class DocumentViews {

	record DocumentView(UUID id, UUID projectId, DocumentType type, String title, String content, String url,
			Info author, Instant createdAt, long version, Long fileSize, String contentType,
			FileStatus fileStatus) {
	}

	private final ActorDirectory actors;

	DocumentViews(ActorDirectory actors) {
		this.actors = actors;
	}

	DocumentView document(Document d) {
		return documents(List.of(d), true).get(0);
	}

	/** {@code withContent=false} per le liste: il Markdown puo' pesare fino a 1 MB. */
	List<DocumentView> documents(Collection<Document> list, boolean withContent) {
		var a = actors.infos(list.stream().map(Document::getAuthorId).distinct().toList());
		return list.stream().map(d -> new DocumentView(d.getId(), d.getProjectId(), d.getType(), d.getTitle(),
				withContent ? d.getContent() : null, d.getUrl(), a.get(d.getAuthorId()), d.getCreatedAt(),
				d.getVersion(), d.getFileSize(), d.getContentType(), d.getFileStatus())).toList();
	}
}
