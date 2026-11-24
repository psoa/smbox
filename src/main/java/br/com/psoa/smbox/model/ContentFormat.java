package br.com.psoa.smbox.model;

/**
 * How {@code Post.content} is stored. A null column (legacy rows) means {@link #PLAIN}.
 */
public enum ContentFormat {
    PLAIN,
    MARKDOWN
}
