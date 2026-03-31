package org.example.backend.service;

import lombok.extern.slf4j.Slf4j;
import org.example.backend.dto.*;
import org.example.backend.model.*;
import org.example.backend.repository.*;
import org.example.backend.utils.JwtUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.cache.annotation.CacheEvict;
import org.example.backend.model.Article.ArticleStatus;
import java.io.IOException;
import java.time.LocalDateTime;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
@Slf4j
@Service
public class ArticleService {
    @Autowired
    private ArticleRepository articleRepository;

    @Autowired
    private ArticleImageService articleImageService;

    @Autowired
    private ArticleVoteRepository articleVoteRepository;

    @Autowired
    private ArticleCollectRepository articleCollectRepository;

    @Autowired
    private UserService userService;

    @Autowired
    private ImageUploadService imageUploadService;

    @Autowired
    private CategoryRepository categoryRepository; // 新增：分类仓库注入

    @Autowired
    private ArticleReportRepository articleReportRepository;

    @Cacheable(value = "articleList", key = "#pageable?.pageNumber?.toString() + '_' + #pageable?.pageSize?.toString()")
    public PageResponse<ArticleListResDTO> getAllArticles(Pageable pageable,Long userId) {
        Sort sort = Sort.by(Sort.Direction.DESC, "createdAt");

        if (pageable == null) {
            pageable = PageRequest.of(0, 10, sort);
        }

        Page<Article> articles = articleRepository.findAllNotDeleted(pageable);
        return PageResponse.fromPage(
                articles.map(article -> ArticleListResDTO.fromArticle(
                        article,
                        isLiked(userId,article.getId(),true),
                        isCollected(userId,article.getId()),articleImageService))
        );
    }

    @CacheEvict(value = "articleDetail", key = "#a0")
    public ArticleDetailDTO createArticle(String title, String summary, String content, String coverImage,
                                          ArticleStatus status, int visibility, String categoryId,
                                          Boolean isOriginal, String originalUrl, Long userId) {
        try {
            User user = userService.findByIdReUser(userId);

            Article article = new Article();
            article.setTitle(title);
            article.setSummary(summary);
            article.setUserId(userId);

            // 处理内容中的图片
            Pattern pattern1 = Pattern.compile("src=['\"](.*?temp_)(.*?)['\"]", Pattern.CASE_INSENSITIVE);
            Matcher matcher1 = pattern1.matcher(content);
            StringBuffer result = new StringBuffer();

            while (matcher1.find()) {
                String tempPart = matcher1.group(1);
                String restPart = matcher1.group(2);
                String newPath = tempPart.replace("temp_", "") + restPart;
                matcher1.appendReplacement(result, "src='" + newPath + "'");
            }
            matcher1.appendTail(result);
            article.setContent(result.toString());

            // 设置其他属性
            article.setCoverImage(coverImage);
            article.setStatus(Article.ArticleStatus.valueOf(String.valueOf(status)));
            article.setVisibility(visibility);
            if (categoryId != null && !categoryId.isEmpty()) {
                article.setCategoryId(Long.parseLong(categoryId));
            }
            article.setIsOriginal(isOriginal != null ? isOriginal : true);
            article.setOriginalUrl(originalUrl);

            // 保存文章
            articleRepository.save(article);
            Long articleId = article.getId();

            // 处理封面图
            if (coverImage != null && coverImage.contains("temp_")) {
                String imageName = coverImage.substring(coverImage.lastIndexOf('/') + 1);
                String newCoverUrl = imageUploadService.saveImage("uploads/temp_cover", imageName, "uploads/cover");
                article.setCoverImage(newCoverUrl);
                articleRepository.save(article);
            }

            // 提取内容中的图片并保存
            Pattern pattern = Pattern.compile("<img[^>]+src\\s*=\\s*['\"]([^'\"]+)['\"][^>]*>");
            Matcher matcher = pattern.matcher(content);

            while (matcher.find()) {
                String imgUrl = matcher.group(1);
                String imageName = imgUrl.substring(imgUrl.lastIndexOf('/') + 1);
                imgUrl = imageUploadService.saveImage("uploads/temp_article", imageName, "uploads/article");
                articleImageService.saveImage(articleId, imgUrl);
            }

            AuthorDTO author = new AuthorDTO(
                    user.getId(),
                    user.getUsername(),
                    user.getNickname(),
                    user.getUserAvatar().getAvatarPath()
            );

            // 构建返回DTO
            ArticleDetailDTO dto = ArticleDetailDTO.fromArticle(article, articleImageService, author);
            dto.setIsCollected(false);
            dto.setVoteStatus(null);

            return dto;
        } catch (Exception e) {
            System.out.println("创建文章失败: {}" + e.getMessage() + e);
            throw new RuntimeException("创建文章失败", e);
        }
    }



    public ArticleShowDetatilDTO getArticleDetailById(Long articleId, Long userId) {
        Article article = articleRepository.findById(articleId)
                .orElseThrow(() -> new RuntimeException("文章不存在"));

        // 权限校验：私密文章仅作者可见
        if (article.getVisibility() == 0 && !article.getUserId().equals(userId)) {
            throw new RuntimeException("无权限查看该私密文章");
        }

        // 浏览量+1
        article.setViewCount(article.getViewCount() + 1);
        articleRepository.save(article);
        User user = userService.findByIdReUser(userId);
        AuthorDTO author = new AuthorDTO(
                user.getId(),
                user.getUsername(),
                user.getNickname(),
                user.getUserAvatar().getAvatarPath()
        );
        // 构建详情DTO

        System.out.println("检查是否点赞："+isLiked(userId,articleId,true));
        System.out.println("检查是否收藏："+isCollected(userId,articleId));

        ArticleShowDetatilDTO dto = ArticleShowDetatilDTO.fromArticle(
                article,
                articleImageService,
                author,
                isCollected(userId,articleId),
                isLiked(userId,articleId,true));



        return dto;
    }

    @Transactional
    @CacheEvict(value = "articleDetail", key = "#a0")
    public ArticleDetailDTO updateArticle(Long id, String title, String summary, String content,
                                          String coverImage, String status, int visibility,
                                          String categoryId, Boolean isOriginal, String originalUrl,
                                          String token) throws IOException {
        Article article = articleRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("文章不存在"));

        Long userId = JwtUtils.getUserIdFromToken(token);
        User user = userService.findByIdReUser(userId);

        if (!article.getUserId().equals(user.getId())) {
            throw new RuntimeException("无权限修改该文章");
        }

        // 处理内容中的图片
        Set<String> originalImgUrls = extractImgUrls(article.getContent());
        Set<String> newImgUrls = extractImgUrls(content);

        // 新增图片处理
        Set<String> addedImgUrls = new HashSet<>(newImgUrls);
        addedImgUrls.removeAll(originalImgUrls);

        for (String imgUrl : addedImgUrls) {
            String imageName = imgUrl.substring(imgUrl.lastIndexOf('/') + 1);
            String newUrl = imageUploadService.saveImage("uploads/temp_article", imageName, "uploads/article");
            content = content.replace(imgUrl, newUrl.replace("\\", "/"));
            articleImageService.saveImage(article.getId(), newUrl);
        }

        // 更新文章属性
        if (title != null) article.setTitle(title);
        if (summary != null) article.setSummary(summary);
        if (content != null) article.setContent(content);
        if (coverImage != null) {
            // 处理封面图
            if (coverImage.contains("temp_")) {
                String imageName = coverImage.substring(coverImage.lastIndexOf('/') + 1);
                coverImage = imageUploadService.saveImage("uploads/temp_cover", imageName, "uploads/cover");
            }
            article.setCoverImage(coverImage);
        }
        if (status != null) article.setStatus(Article.ArticleStatus.valueOf(status));
        article.setVisibility(visibility);
        if (categoryId != null) article.setCategoryId(Long.valueOf(categoryId));
        if (isOriginal != null) article.setIsOriginal(isOriginal);
        if (originalUrl != null) article.setOriginalUrl(originalUrl);

        Article updatedArticle = articleRepository.save(article);
        AuthorDTO author = new AuthorDTO(
                user.getId(),
                user.getUsername(),
                user.getNickname(),
                user.getUserAvatar().getAvatarPath()
        );
        // 构建返回DTO
        ArticleDetailDTO dto = ArticleDetailDTO.fromArticle(updatedArticle, articleImageService, author);
        dto.setIsCollected(articleCollectRepository.existsByUserIdAndArticleId(userId, id));
        Optional<ArticleVote> vote = articleVoteRepository.findByUserIdAndArticleId(userId, id);
        dto.setVoteStatus(vote.map(ArticleVote::getVoteType).orElse(null));

        return dto;
    }

    // 辅助方法：提取图片URL
    private Set<String> extractImgUrls(String content) {
        Set<String> imgUrls = new HashSet<>();
        if (content == null) return imgUrls;

        Pattern pattern = Pattern.compile("<img[^>]+src\\s*=\\s*['\"]([^'\"]+)['\"][^>]*>");
        Matcher matcher = pattern.matcher(content);

        while (matcher.find()) {
            imgUrls.add(matcher.group(1));
        }

        return imgUrls;
    }

    @Transactional
    @CacheEvict(value = "articleDetail", key = "#a0")
    public void deleteArticle(Long articleId, Long userId) {
        Article article = articleRepository.findById(articleId)
                .orElseThrow(() -> new RuntimeException("文章不存在"));


        User user = userService.findByIdReUser(userId);
        if(user == null) {
            throw  new RuntimeException("用户不存在");
        }
        if (!article.getUserId().equals(user.getId())) {
            throw new RuntimeException("无权限删除该文章");
        }

        // 逻辑删除：修改状态为DELETED
        article.setStatus(Article.ArticleStatus.DELETED);
        articleRepository.save(article);

        // 可选：删除关联图片
        articleImageService.deleteImagesByArticleId(articleId);
    }

    // 点赞/点踩文章
    @Transactional
    public String voteArticle(Long articleId, Boolean voteType, Long userId) {
        Article article = findArticleById(articleId);

        User user = userService.findByIdReUser(userId);
        Optional<ArticleVote> existingVote = articleVoteRepository.findByUserIdAndArticleId(userId, articleId);

        if (existingVote.isPresent()) {
            return handleExistingVote(existingVote.get(), voteType, article);
        } else {
            return createNewVote(article, user, voteType);
        }
    }

    private Article findArticleById(Long articleId) {
        return articleRepository.findById(articleId)
                .orElseThrow(() -> new RuntimeException("文章不存在"));
    }

    private User findUserByUsername(String username) {
        return userService.findByUsername(username)
                .orElseThrow(() -> new RuntimeException("用户不存在"));
    }

    private String handleExistingVote(ArticleVote existingVote, Boolean voteType, Article article) {
        if (existingVote.getVoteType().equals(voteType)) {
            // 取消投票
            articleVoteRepository.delete(existingVote);
            // 更新点赞数
            if (voteType) {
                article.setLikeCount(Math.max(0, article.getLikeCount() - 1));
            }
            articleRepository.save(article);
            return voteType ? "取消点赞成功" : "取消点踩成功";
        } else {
            // 更改投票类型
            existingVote.setVoteType(voteType);
            articleVoteRepository.save(existingVote);
            return voteType ? "点赞成功" : "点踩成功";
        }
    }

    private String createNewVote(Article article, User user, Boolean voteType) {
        ArticleVote newVote = new ArticleVote();
        newVote.setUserId(user.getId());
        // 核心修复1：显式赋值 articleId（必须，满足非空约束）
        newVote.setArticleId(article.getId());
        // 保留 setArticle(article)：增强查询时的关联便利性，不影响插入（因为 insertable = false）
        newVote.setArticle(article);
        newVote.setVoteType(voteType);
        articleVoteRepository.save(newVote);

        // 更新点赞数
        if (voteType) {
            article.setLikeCount(article.getLikeCount() + 1);
            articleRepository.save(article);
        }

        return voteType ? "点赞操作成功" : "点踩操作成功";
    }

    // 收藏文章
    @Transactional
    public void collectArticle(Long articleId, Long userId) {
        Article article = articleRepository.findById(articleId)
                .orElseThrow(() -> new RuntimeException("文章不存在"));

        if (articleCollectRepository.existsByUserIdAndArticleId(userId, articleId)) {
            throw new RuntimeException("已收藏该文章，无需重复收藏");
        }

        ArticleCollect collect = new ArticleCollect();
        collect.setUserId(userId);
        collect.setArticleId(articleId);
        articleCollectRepository.save(collect);

        // 更新收藏数
        article.setCollectCount(article.getCollectCount() + 1);
        articleRepository.save(article);
    }

    // 取消收藏文章
    @Transactional
    public void cancelCollectArticle(Long articleId, Long userId) {
        if (!articleCollectRepository.existsByUserIdAndArticleId(userId, articleId)) {
            throw new RuntimeException("未收藏该文章，无法取消");
        }

        articleCollectRepository.deleteByUserIdAndArticleId(userId, articleId);

        // 更新收藏数
        Article article = articleRepository.findById(articleId).orElseThrow(() -> new RuntimeException("文章不存在"));
        article.setCollectCount(Math.max(0, article.getCollectCount() - 1));
        articleRepository.save(article);
    }

    // 检查是否收藏
    public boolean isArticleCollected(Long articleId, Long userId) {
        if (userId == null) return false;
        return articleCollectRepository.existsByUserIdAndArticleId(userId, articleId);
    }

    // 搜索文章
    public Page<Article> searchArticles(String keyword, Pageable pageable) {
        return articleRepository.searchArticles(keyword, pageable);
    }

    // 获取我的文章
    public Page<Article> getMyArticlesByParams(int page, int size, String status, Long userId, String keyword) {
        Pageable pageable = PageRequest.of(page, size);

        if ("ALL".equals(status)) {
            if (keyword.isEmpty()) {
                return articleRepository.findByUserId(userId, pageable);
            } else {
                return articleRepository.findByUserIdAndKeyword(userId, keyword, pageable);
            }
        } else {
            Article.ArticleStatus statusEnum = Article.ArticleStatus.valueOf(status);
            if (keyword.isEmpty()) {
                return articleRepository.findByUserIdAndStatus(userId, statusEnum, pageable);
            } else {
                return articleRepository.findByUserIdAndStatusAndKeyword(userId, statusEnum, keyword, pageable);
            }
        }
    }

    // 获取收藏的文章
    public PageResponse<ArticleCollectedDTO> getCollectedArticles(Long userId, Pageable pageable) {
        Page<Article> articles = articleCollectRepository.findCollectedArticlesByUserId(userId, pageable);
        return PageResponse.fromPage(
                articles.map(article -> ArticleCollectedDTO.fromArticle(article, articleImageService))
        );
    }

    // 获取收藏文章数量
    public long getCollectedArticleCount(Long userId) {
        return articleCollectRepository.countByUserId(userId);
    }



    /**
     * 获取所有分类的树形结构（用于前端树形选择器、导航栏）
     * @return 树形分类列表（顶级分类 parentId 为 null）
     */
    public List<CategoryTreeDTO> getCategoryTree() {
        try {
            // 1. 查询所有平级分类（从数据库获取）
            List<Category> flatCategoryList = categoryRepository.findAllByOrderByIdAsc();
            if (flatCategoryList.isEmpty()) {
                return new ArrayList<>();
            }

            // 2. 转换为 CategoryTreeDTO 平级列表
            List<CategoryTreeDTO> flatTreeDTOList = flatCategoryList.stream()
                    .map(CategoryTreeDTO::fromCategory)
                    .toList();

            // 3. 构建树形结构（核心：递归关联父分类与子分类）
            return buildCategoryTree(flatTreeDTOList, null);
        } catch (Exception e) {
            log.error("获取树形分类失败: {}", e.getMessage(), e);
            throw new RuntimeException("获取树形分类失败", e);
        }
    }
    /**
     * 辅助方法：递归构建分类树形结构
     * @param flatCategoryList 平级分类 DTO 列表
     * @param parentId 父分类 ID（顶级分类为 null）
     * @return 某一级别的子分类树形列表
     */
    private List<CategoryTreeDTO> buildCategoryTree(List<CategoryTreeDTO> flatCategoryList, Long parentId) {
        // 1. 筛选当前父分类下的所有子分类
        List<CategoryTreeDTO> children = flatCategoryList.stream()
                .filter(category -> Objects.equals(category.getParentId(), parentId))
                .collect(java.util.stream.Collectors.toList());

        // 2. 递归为每个子分类构建其子分类列表
        for (CategoryTreeDTO child : children) {
            child.setChildren(buildCategoryTree(flatCategoryList, child.getId()));
        }

        return children;
    }


    // ========== 新增：1. existsByUserIdAndArticleId（判断是否已收藏） ==========
    /**
     * 判断指定用户是否收藏了指定文章
     * @param userId 用户ID
     * @param articleId 文章ID
     * @return true=已收藏，false=未收藏
     */
    public boolean isCollected(Long userId, Long articleId) {
        // 入参非空校验（避免仓库查询抛空指针，与现有代码风格对齐）
        if (userId == null || articleId == null) {
            return false;
        }
        // 调用仓库已有方法，直接返回结果
        return articleCollectRepository.existsByUserIdAndArticleId(userId, articleId);
    }

    // ========== 新增：2. existsByUserIdAndArticleIdAndVoteType（判断是否已点赞/点踩） ==========
    /**
     * 判断指定用户对指定文章是否有指定类型的投票（点赞/点踩）
     * @param userId 用户ID
     * @param articleId 文章ID
     * @param voteType 投票类型：true=点赞，false=点踩
     * @return true=有该类型投票，false=无该类型投票
     */
    public boolean isLiked(Long userId, Long articleId, Boolean voteType) {
        // 入参非空校验（与现有代码风格对齐，避免仓库查询抛空指针）
        if (userId == null || articleId == null || voteType == null) {
            return false;
        }
        // 调用仓库方法（若仓库无该方法，需在 ArticleVoteRepository 中添加，下方有补充说明）
        return articleVoteRepository.existsByUserIdAndArticleIdAndVoteType(userId, articleId, voteType);
    }

    // ========== 新增：文章举报核心方法 ==========
    @Transactional
    public void reportArticle(Long articleId, String reason, String description, Long userId) {
        // 1. 校验文章是否存在
        Article article = articleRepository.findById(articleId)
                .orElseThrow(() -> new RuntimeException("文章不存在"));

        // 2. 校验举报人（用户）是否存在
        User reporter = userService.findByIdReUser(userId);
        if (reporter == null) {
            throw new RuntimeException("用户不存在");
        }

        // 3. 校验是否重复举报（待处理/已通过的举报视为重复，禁止提交）
        List<ReportStatus> validStatuses = Arrays.asList(
                ReportStatus.PENDING,
                ReportStatus.APPROVED
        );
        boolean hasReported = articleReportRepository.existsByArticleIdAndReporterIdAndStatusIn(
                articleId, reporter.getId(), validStatuses
        );
        if (hasReported) {
            throw new RuntimeException("你已举报过该文章，请勿重复提交");
        }

        // 4. 构建文章举报实体
        ArticleReport articleReport = new ArticleReport();
        articleReport.setArticle(article);
        articleReport.setReporter(reporter);
        articleReport.setReason(reason); // 直接存入字符串（与你的ArticleReport实体一致）
        articleReport.setDescription(description);
        articleReport.setStatus(ReportStatus.PENDING); // 默认待处理

        // 5. 保存举报记录
        articleReportRepository.save(articleReport);

        articleRepository.save(article);
    }


}