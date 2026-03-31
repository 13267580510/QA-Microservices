package org.example.article.service;

import jakarta.persistence.criteria.Predicate;

import org.example.article.dto.ArticleDetailDTO;
import org.example.article.dto.ArticleShowDetatilDTO;
import org.example.article.dto.AuthorDTO;
import org.example.article.dto.CategoryTreeDTO;
import org.example.article.model.*;
import org.example.article.repository.*;
import org.example.common.exception.BusinessException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.io.IOException;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.example.article.utils.JwtUtils;
@Service
public class ArticleService {
    
    @Autowired
    private ArticleRepository articleRepository;
    
    @Autowired
    private ArticleImageRepository articleImageRepository;
    
    @Autowired
    private ArticleVoteRepository articleVoteRepository;
    
    @Autowired
    private ArticleCollectRepository articleCollectRepository;
    
    @Autowired
    private UserClientService userClientService;

    @Autowired
    private ImageUploadService imageUploadService;
    @Autowired
    private ArticleImageService articleImageService;

    @Autowired
    private CategoryRepository categoryRepository;

    public ArticleDetailDTO createArticle(String title, String summary, String content, String coverImage,
                                          ArticleStatus status, int visibility, String categoryId,
                                          Boolean isOriginal, String originalUrl, Long userId) {
        try {
            User user = userClientService.findById(userId).orElse(null);
            if (user == null) {
                throw new IllegalArgumentException("User not found");
            }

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
            article.setStatus(ArticleStatus.valueOf(String.valueOf(status)));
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
                // 从 coverImage 中提取文件名
                String imageName = coverImage.substring(coverImage.lastIndexOf('/') + 1);

                // 直接使用完整路径调用
                String newCoverUrl = imageUploadService.saveImage(
                        "temp_cover",  // 临时子目录
                        imageName,      // 文件名
                        "cover"         // 目标子目录
                );
                article.setCoverImage(newCoverUrl);
                articleRepository.save(article);
            }

            // 提取内容中的图片并保存
            Pattern pattern = Pattern.compile("<img[^>]+src\\s*=\\s*['\"]([^'\"]+)['\"][^>]*>");
            Matcher matcher = pattern.matcher(content);

            while (matcher.find()) {
                String imgUrl = matcher.group(1);
                String imageName = imgUrl.substring(imgUrl.lastIndexOf('/') + 1);
                imgUrl = imageUploadService.saveImage("uploads/temp_article", "uploads/article");
                articleImageService.saveImage(articleId, imgUrl);
            }

            String avatarPath = null;
            if (user.getUserAvatar() != null) {
                avatarPath = user.getUserAvatar().getAvatarPath();
            }else{
                avatarPath = "/uploads/avatars/default.png";
            }

            AuthorDTO author = new AuthorDTO(
                    user.getId(),
                    user.getUsername(),
                    user.getNickname(),
                    avatarPath  // 如果头像为空则传递 null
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
            ArticleStatus statusEnum = ArticleStatus.valueOf(status);
            if (keyword.isEmpty()) {
                return articleRepository.findByUserIdAndStatus(userId, statusEnum, pageable);
            } else {
                return articleRepository.findByUserIdAndStatusAndKeyword(userId, statusEnum, keyword, pageable);
            }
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
        User user = (userClientService.findById(userId)).get();
        // 安全获取头像路径
        String userAvatarPath = "/uploads/avatars/default.png";  // 默认头像
        if (user.getUserAvatar() != null) {
            String avatarPath = user.getUserAvatar().getAvatarPath();
            if (avatarPath != null && !avatarPath.trim().isEmpty()) {
                userAvatarPath = avatarPath;
                System.out.println("UserAvatarPath: " + userAvatarPath);
            } else {
                System.out.println("该用户头像路径为空，使用默认头像");
            }
        } else {
            System.out.println("该用户没有头像信息，使用默认头像");
        }
        AuthorDTO author = new AuthorDTO(
                user.getId(),
                user.getUsername(),
                user.getNickname(),
                userAvatarPath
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

    public Article getArticleById(Long id) {
        // 增加浏览量
        Article article = articleRepository.findById(id).orElse(null);
        if (article != null) {
            article.setViewCount(article.getViewCount() + 1);
            articleRepository.save(article);
        }
        return article;
    }
    
    public List<ArticleImage> getArticleImages(Long articleId) {
        return articleImageRepository.findByArticleId(articleId);
    }
    
    public Page<Article> searchArticles(String keyword, Pageable pageable) {
        return articleRepository.findByTitleContainingOrContentContaining(keyword, keyword, pageable);
    }
    
    public Page<Article> getArticlesByUserId(Long userId, Pageable pageable) {
        return articleRepository.findByUserId(userId, pageable);
    }
    
    public Page<Article> getArticlesByCategoryId(Long categoryId, Pageable pageable) {
        return articleRepository.findByCategoryId(categoryId, pageable);
    }
    
    public Page<Article> getMostViewedArticles(Pageable pageable) {
        return articleRepository.findMostViewed(ArticleStatus.PUBLISHED, pageable);
    }
    
    public Page<Article> getMostLikedArticles(Pageable pageable) {
        return articleRepository.findMostLiked(ArticleStatus.PUBLISHED, pageable);
    }
    
    public Page<Article> getLatestArticles(Pageable pageable) {
        return articleRepository.findLatest(ArticleStatus.PUBLISHED, pageable);
    }
    /**
     * 获取文章列表（支持多条件组合查询和动态排序）
     *
     * @param keyword 搜索关键词（标题或内容）
     * @param userId 用户ID
     * @param categoryId 分类ID
     * @param sort 排序方式：viewed-浏览量最多，voted-投票数最多，latest-最新发布
     * @param page 页码
     * @param size 每页大小
     * @return 分页文章列表
     */
    public Page<Article> getAllArticles(String keyword, Long userId, Long categoryId,
                                        String sort, int page, int size) {
        // 1. 构建动态排序
        Sort dynamicSort = buildSort(sort);

        // 2. 创建分页对象（应用排序）
        Pageable pageable = PageRequest.of(page, size, dynamicSort);

        // 3. 构建动态查询条件
        Specification<Article> specification = buildSpecification(keyword, userId, categoryId);

        // 4. 执行查询（使用Specification和动态排序）
        return articleRepository.findAll(specification, pageable);
    }

    /**
     * 构建动态排序
     */
    private Sort buildSort(String sort) {
        if ("viewed".equals(sort)) {
            return Sort.by(Sort.Direction.DESC, "viewCount");
        } else if ("voted".equals(sort)) {
            return Sort.by(Sort.Direction.DESC, "voteCount");
        } else {
            // 默认按创建时间倒序
            return Sort.by(Sort.Direction.DESC, "createdAt");
        }
    }

    /**
     * 获取所有分类的树形结构（用于前端树形选择器、导航栏）
     * @return 树形分类列表（顶级分类 parentId 为 null）
     */
    public List<CategoryTreeDTO> getCategoryTree() {
        try {
            // 1. 查询所有平级分类（从数据库获取）
            List<Category> flatCategoryList =  categoryRepository.findAllByOrderByIdAsc();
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
            System.err.println("获取树形分类失败: " + e.getMessage());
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

    /**
     * 构建动态查询条件（使用 Specification）
     */
    private Specification<Article> buildSpecification(String keyword, Long userId, Long categoryId) {
        return (root, query, criteriaBuilder) -> {
            List<Predicate> predicates = new ArrayList<>();

            // 1. 只查询已发布的文章（排除已删除的文章）
            predicates.add(criteriaBuilder.notEqual(root.get("status"), ArticleStatus.DELETED));
            predicates.add(criteriaBuilder.equal(root.get("status"), ArticleStatus.PUBLISHED));

            // 2. 关键词搜索（标题或内容）
            if (StringUtils.hasText(keyword)) {
                Predicate titleLike = criteriaBuilder.like(root.get("title"), "%" + keyword + "%");
                Predicate contentLike = criteriaBuilder.like(root.get("content"), "%" + keyword + "%");
                predicates.add(criteriaBuilder.or(titleLike, contentLike));
            }

            // 3. 用户ID过滤
            if (userId != null) {
                predicates.add(criteriaBuilder.equal(root.get("userId"), userId));
            }

            // 4. 分类ID过滤
            if (categoryId != null) {
                predicates.add(criteriaBuilder.equal(root.get("categoryId"), categoryId));
            }

            return criteriaBuilder.and(predicates.toArray(new Predicate[0]));
        };
    }
    
    /**
     * 获取所有文章（无任何查询条件，只排除已删除的文章）
     */
    public Page<Article> getAllArticlesWithoutConditions(String sort, int page, int size) {
        // 1. 构建动态排序
        Sort dynamicSort = buildSort(sort);

        // 2. 创建分页对象（应用排序）
        Pageable pageable = PageRequest.of(page, size, dynamicSort);

        // 4. 执行查询
        return articleRepository.findAll(pageable);
    }
    
    /**
     * 获取所有文章（包括非发布状态，用于调试）
     */
    public Page<Article> getAllArticlesForDebug(String keyword, Long userId, Long categoryId,
                                               String sort, int page, int size) {
        // 1. 构建动态排序
        Sort dynamicSort = buildSort(sort);

        // 2. 创建分页对象（应用排序）
        Pageable pageable = PageRequest.of(page, size, dynamicSort);

        // 3. 构建动态查询条件（排除已删除的文章）
        Specification<Article> specification = (root, query, criteriaBuilder) -> {
            List<Predicate> predicates = new ArrayList<>();

            // 排除已删除的文章
            predicates.add(criteriaBuilder.notEqual(root.get("status"), ArticleStatus.DELETED));

            // 关键词搜索（标题或内容）
            if (StringUtils.hasText(keyword)) {
                Predicate titleLike = criteriaBuilder.like(root.get("title"), "%" + keyword + "%");
                Predicate contentLike = criteriaBuilder.like(root.get("content"), "%" + keyword + "%");
                predicates.add(criteriaBuilder.or(titleLike, contentLike));
            }

            // 用户ID过滤
            if (userId != null) {
                predicates.add(criteriaBuilder.equal(root.get("userId"), userId));
            }

            // 分类ID过滤
            if (categoryId != null) {
                predicates.add(criteriaBuilder.equal(root.get("categoryId"), categoryId));
            }

            return criteriaBuilder.and(predicates.toArray(new Predicate[0]));
        };

        // 4. 执行查询
        return articleRepository.findAll(specification, pageable);
    }
    
    // @Transactional
    // public Article updateArticle(Long id, String title, String content, Long categoryId, String categoryName) {
    //     Article article = articleRepository.findById(id).orElse(null);
    //     if (article != null) {
    //         article.setTitle(title);
    //         article.setContent(content);
    //         article.setCategoryId(categoryId);
    //         article.setCategoryName(categoryName);
    //         articleRepository.save(article);
    //     }
    //     return article;
    // }
    @Transactional
    public ArticleDetailDTO updateArticle(Long id, String title, String summary, String content,
                                          String coverImage, String status, int visibility,
                                          String categoryId, Boolean isOriginal, String originalUrl,
                                          String token) throws IOException {
        Article article = articleRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("文章不存在"));

        Long userId = JwtUtils.getUserIdFromToken(token);
        System.out.println("执行！");
        User user = userClientService.findById(userId)
                    .orElseThrow(() -> new RuntimeException("用户不存在"));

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
            String newUrl = imageUploadService.saveImage("temp_article", imageName, "article");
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
                coverImage = imageUploadService.saveImage("temp_cover", imageName, "cover");
            }
            article.setCoverImage(coverImage);
        }
        article.setStatus(ArticleStatus.AUDITING);
        article.setVisibility(visibility);
        if (categoryId != null) article.setCategoryId(Long.valueOf(categoryId));
        if (isOriginal != null) article.setIsOriginal(isOriginal);
        if (originalUrl != null) article.setOriginalUrl(originalUrl);

        Article updatedArticle = articleRepository.save(article);
        String authorAvatarPath = "";
        if(user.getUserAvatar()==null){
            authorAvatarPath = "defalut";
        }
        AuthorDTO author = new AuthorDTO(
                user.getId(),
                user.getUsername(),
                user.getNickname(),
                authorAvatarPath
        );
        // 构建返回DTO
        ArticleDetailDTO dto = ArticleDetailDTO.fromArticle(updatedArticle, articleImageService, author);
        dto.setIsCollected(articleCollectRepository.existsByUserIdAndArticleId(userId, id));
        Optional<ArticleVote> vote = articleVoteRepository.findByUserIdAndArticleId(userId, id);
        dto.setVoteStatus(vote.map(v -> v.getVoteType() != null).orElse(false));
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
    public void deleteArticle(Long id) {
        // 删除文章相关的所有数据
            articleImageRepository.deleteByArticleId(id);
        articleVoteRepository.deleteAllByArticleId(id);
        articleCollectRepository.deleteAllByArticleId(id);
        articleRepository.deleteById(id);
    }
    
     // 点赞/点踩文章
    @Transactional
    public String voteArticle(Long articleId, Boolean voteType, Long userId) {
        Article article = findArticleById(articleId);

        User user = userClientService.findById(userId).orElseThrow(() -> new RuntimeException("用户不存在"));
        Optional<ArticleVote> existingVote = articleVoteRepository.findByUserIdAndArticleId(userId, articleId);

        if (existingVote.isPresent()) {
            return handleExistingVote(existingVote.get(), voteType, article);
        } else {
            return createNewVote(article, user, voteType);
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


    private Article findArticleById(Long articleId) {
        return articleRepository.findById(articleId)
                .orElseThrow(() -> new RuntimeException("文章不存在"));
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
    
    private void updateArticleVoteCount(Long articleId) {
        Integer upvotes = articleVoteRepository.countByArticleIdAndVoteType(articleId, true);
       
        Article article = articleRepository.findById(articleId).orElse(null);
        if (article != null) {
            article.setLikeCount(upvotes);
            articleRepository.save(article);
        }
    }
    
    @Transactional
    public void collectArticle(Long articleId, Long userId) {
        // 检查是否已经收藏
        Optional<ArticleCollect> existingCollect = articleCollectRepository.findByArticleIdAndUserId(articleId, userId);
        if (!existingCollect.isPresent()) {
            ArticleCollect collect = new ArticleCollect();
            collect.setArticleId(articleId);
            collect.setUserId(userId);
            articleCollectRepository.save(collect);
        }
    }

    @Transactional
    public void uncollectArticle(Long collectId, Long userId) {
        ArticleCollect collect = articleCollectRepository.findById(collectId)
                .orElseThrow(() -> new BusinessException("收藏记录不存在"));

        // 可选：校验该收藏是否属于当前用户
        if (!collect.getUserId().equals(userId)) {
            throw new BusinessException("无权操作");
        }

        articleCollectRepository.delete(collect);
    }
    
    public boolean isCollected(Long articleId, Long userId) {
        return articleCollectRepository.findByArticleIdAndUserId(articleId, userId).isPresent();
    }
    
    public Page<ArticleCollect> getCollectedArticles(Long userId, Pageable pageable) {
        return articleCollectRepository.findByUserId(userId, pageable);
    }
}
