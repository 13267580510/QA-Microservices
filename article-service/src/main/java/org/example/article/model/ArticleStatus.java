package org.example.article.model;

//状态：DRAFT-草稿，PUBLISHED-已发布，AUDITING-审核中，AUDIT_FAILED-审核失败，DELETED-已删除
public enum ArticleStatus {
    DRAFT,
    PUBLISHED,
    AUDITING,
    AUDIT_FAILED,
    DELETED
}
