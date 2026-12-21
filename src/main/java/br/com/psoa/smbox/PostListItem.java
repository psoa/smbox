package br.com.psoa.smbox;

import java.util.Set;

import br.com.psoa.smbox.model.Category;
import br.com.psoa.smbox.model.Post;

/**
 * A post on the list page with its preview precomputed by {@code PostTextService}, so
 * {@code fragments/post-list.html} only prints it. Exposes the post fields the template reads.
 */
public class PostListItem {

    private final Post post;
    private final String preview;

    public PostListItem(Post post, String preview) {
        this.post = post;
        this.preview = preview;
    }

    public Long getId() {
        return post.getId();
    }

    public String getSubject() {
        return post.getSubject();
    }

    public String getDate() {
        return post.getDate();
    }

    public Set<Category> getCategories() {
        return post.getCategories();
    }

    public String getPreview() {
        return preview;
    }
}
