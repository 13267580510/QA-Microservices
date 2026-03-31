package org.example.qa.service;

import org.example.qa.dto.*;
import org.example.qa.converter.QuestionConverter;
import org.example.qa.model.*;
import org.example.qa.repository.*;
import org.example.qa.utils.JwtUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.domain.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.beans.factory.annotation.Value;

import java.io.IOException;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Service
public class QuestionService {

    @Autowired
    private AnswerImageRepository answerImageRepository;

    @Autowired
    private QuestionImageRepository questionImageRepository;

    @Autowired
    private QuestionRepository questionRepository;

    @Autowired
    private UserClientService userClientService;

    @Autowired
    private AnswerRepository answerRepository;

    @Autowired
    private QuestionVoteRepository questionVoteRepository;

    @Autowired
    private QuestionReportRepository questionReportRepository;

    @Autowired
    private QuestionImageService questionImageService;

    @Autowired
    private ImageUploadService imageUploadService;

    @Autowired
    private CategoryRepository categoryRepository;

    // ========== 关键改动1：新增注入 AnswerVoteRepository ==========
    @Autowired
    private AnswerVoteRepository answerVoteRepository;

    @Autowired
    private QuestionCollectRepository questionCollectRepository;

    // ========== 核心新增：注入转换器 ==========
    @Autowired
    private QuestionConverter questionConverter;


    @Value("${upload.path}")
    private String uploadPath;

    @Cacheable(value = "questionList", key = "#pageable?.pageNumber?.toString() + '_' + #pageable?.pageSize?.toString()")
    public PageResponse<QuestionListResDTO> getAllQuestions(Pageable pageable,Long userId) {
        Sort sort = Sort.by(Sort.Direction.DESC, "createdTime");
        if (pageable == null) {
            pageable = PageRequest.of(0, 10,sort);
        }

        Page<Question> questions = questionRepository.findAll(pageable);
        return PageResponse.fromPage(
                questions.map(question -> QuestionListResDTO.fromQuestion(question,hasVoted(question.getId(),userId),questionImageService,countLike(question.getId())))
        );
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
     * 获取用户的问题列表（分页）
     * @param userId 用户ID
     * @param pageable 分页参数
     * @return 用户的问题列表
     */
    @Cacheable(value = "userQuestionList", key = "#userId + '_' + #pageable.pageNumber + '_' + #pageable.pageSize")
    public PageResponse<QuestionSelfResDTO> getUserQuestions(Long userId, Pageable pageable) {
        try {
            // 获取用户的问题列表
            Page<Question> questions = questionRepository.findByUserId(userId, pageable);
            
            // 转换为DTO
            return PageResponse.fromPage(
                    questions.map(question -> QuestionSelfResDTO.fromQuestion(question, questionImageService))
            );
        } catch (Exception e) {
            System.err.println("获取用户问题列表失败: " + e.getMessage());
            throw new RuntimeException("获取用户问题列表失败", e);
        }
    }

    // 新增方法：返回热门问题（前30条，按点赞+浏览量排序）
    @Cacheable(value = "questionList", key = "'hot_30'") // 独立缓存key，避免和普通列表冲突
    public PageResponse<QuestionListResDTO> getHotQuestions(Pageable pageable, UserInfoDTO user) {
        // 1. 调用仓库方法，查询热门问题（只查正常状态）
        List<Question> hotQuestions = questionRepository.findTop30ByStatusOrderByLikeCountDescViewCountDesc(
                Question.QuestionStatus.NORMAL
        );

        if (pageable == null) {
            pageable = PageRequest.of(0, 10);
        }
        if(user.getAvatar()==null){
            user.setAvatar ("/uploads/avatars/21064cfd-3b15-4c93-9e2a-6d20703074fa.jpg");
        }
        // 2. 转换为 QuestionResponseDTO 列表（复用现有DTO转换逻辑）
        List<QuestionListResDTO> hotQuestionDTOs = hotQuestions.stream()
                .map(question -> QuestionListResDTO.fromQuestion(question,hasVoted(question.getId(),user.getId()), questionImageService,countLike(question.getId())))
                .collect(Collectors.toList());

        // 3. 封装为 Page（因为 PageResponse.fromPage() 需要 Page 类型参数）
        //    页码：0，每页大小：30，总条数：hotQuestions.size()（实际就是30或更少）
        Page<QuestionListResDTO> questionPage = new PageImpl<>(
                hotQuestionDTOs,
                PageRequest.of(pageable.getPageNumber(), pageable.getPageSize()),
                hotQuestions.size()
        );

        // 4. 复用 PageResponse 封装返回（和 getAllQuestions 格式一致，前端无需修改接收逻辑）
        return PageResponse.fromPage(questionPage);
    }

    @CacheEvict(value = {"questionList", "userQuestionList", "questionsDetail"}, allEntries = true)
    public QuestionDetailDTO createQuestion(String title, String content, String token, String categoryId, Long userId) {
        try {
            System.out.println("执行！");
            UserInfoDTO user = userClientService.findById(userId)
                    .orElseThrow(() -> new RuntimeException("用户不存在"));
            Question question = new Question();
            question.setTitle(title);
            System.out.println("nickname:" + user.getNickname());
            question.setUserId(user.getId());

            // 创建QuestionContent并关联
            QuestionContent questionContent = new QuestionContent();
            // 正则表达式：匹配 src 属性值中的 "temp_" 字符串（不区分大小写）
            Pattern pattern1 = Pattern.compile("src=['\"](.*?temp_)(.*?)['\"]", Pattern.CASE_INSENSITIVE);
            Matcher matcher1 = pattern1.matcher(content);

            // 构建替换后的内容
            StringBuffer result = new StringBuffer();
            while (matcher1.find()) {
                // 提取匹配到的分组：group(1) 是 "temp_" 前的路径，group(2) 是剩余部分
                String tempPart = matcher1.group(1); // 例如："http://127.0.0.1:8080/uploads/"
                String restPart = matcher1.group(2); // 例如："4f38eb1e-d103-4382-9903-55dacb3967db_100 (3).png"

                // 删除 "temp_" 部分
                String newPath = tempPart.replace("temp_", "") + restPart;

                // 替换到原内容中
                matcher1.appendReplacement(result, "src='" + newPath + "'");
            }
            matcher1.appendTail(result);
            questionContent.setContent(result.toString());
            questionContent.setQuestion(question);
            question.setContent(questionContent);
            question.setCategoryId(Long.parseLong(categoryId));

            // 保存问题到数据库
            questionRepository.save(question);

            // 获取创建后的问题的questionId
            Long questionId = question.getUserId();

            // 提取content中所有img标签的src属性
            Pattern pattern = Pattern.compile("<img[^>]+src\\s*=\\s*['\"]([^'\"]+)['\"][^>]*>");
            Matcher matcher = pattern.matcher(content);
            while (matcher.find()) {
                String imgUrl = matcher.group(1);
                // 获取图片名称
                String imageName = imgUrl.substring(imgUrl.lastIndexOf('/') + 1);
                imgUrl = imageUploadService.saveImage("temp_question",imageName,"questionImg");
                // 创建QuestionImage对象并保存到数据库
                questionImageService.saveImage(questionId,imgUrl);
            }

            // ========== 核心改动：替换为转换器调用 ==========
            return questionConverter.convertToDetailDTO(question, userId);

        } catch (Exception e) {
            // 记录异常日志
            System.out.println("创建问题失败: {}" + e.getMessage() + e);
            // 重新抛出异常，让全局异常处理器处理
            throw new RuntimeException("创建问题失败", e);
        }
    }


    public QuestionDetailDTO getQuestionDetailById(Long questionId,Long userId) {
        Question question = questionRepository.findById(questionId)
                .orElseThrow(() -> new RuntimeException("问题不存在"));
        // 将问题的浏览量加 1
        question.setViewCount(question.getViewCount() + 1);
        questionRepository.save(question);

        // ========== 核心改动：替换为转换器调用 ==========
        return questionConverter.convertToDetailDTO(question, userId);
    }

    @Transactional
//    @CacheEvict(value = "questionsDetail", key = "#a0")
    @CacheEvict(value = {"questionList", "userQuestionList", "questionsDetail"}, key = "#id")
    public QuestionDetailDTO updateQuestion(Long id, String title, String content, String categoryId, String token) throws IOException {
        System.out.println("执行修改问题i");
        Question question = questionRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("问题不存在"));

        Long userId = JwtUtils.getUserIdFromToken(token);
        System.out.println("userId:" + userId);
        UserInfoDTO user = userClientService.findById(userId)
                .orElseThrow(() -> new RuntimeException("用户不存在"));
        System.out.println("user:" + user);

        if (!question.getUserId().equals(user.getId())) {
            throw new RuntimeException("无权限修改该问题");
        }

        // 提取原始content中的img标签src
        Set<String> originalImgUrls = extractImgUrls(question.getContent().getContent());

        // 处理更新后的content
        if (content != null) {
            QuestionContent questionContent = question.getContent();
            if (questionContent == null) {
                questionContent = new QuestionContent();
                questionContent.setQuestion(question);
            }

            // 提取新content中的img标签src
            Set<String> newImgUrls = extractImgUrls(content);

            // 找出新增的图片URL
            Set<String> addedImgUrls = new HashSet<>(newImgUrls);
            addedImgUrls.removeAll(originalImgUrls);

            // 处理新增的图片：从临时目录移动到正式目录
            for (String imgUrl : addedImgUrls) {
                String imageName = imgUrl.substring(imgUrl.lastIndexOf('/') + 1);
                String newUrl = imageUploadService.saveImage("temp_question", imageName, "questionImg");

                // 替换content中的临时URL为正式URL
                content = content.replace(imgUrl, newUrl.replace("\\", "/"));

                // 保存图片信息到数据库
                questionImageService.saveImage(question.getId(), newUrl);
            }

            questionContent.setContent(content);
            question.setContent(questionContent);
        }

        if (title != null) {
            question.setTitle(title);
        }

        // 处理 categoryId
        if (categoryId != null) {
            question.setCategoryId(Long.valueOf(categoryId));
        }
        Question questionRes = questionRepository.save(question);

        // ========== 核心改动：替换为转换器调用 ==========
        return questionConverter.convertToDetailDTO(questionRes, userId);
    }

    // 辅助方法：提取content中的img标签src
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


    // 新增删除问题方法，并增加权限鉴别
    

    @Transactional
// 1. 清理问题详情缓存（原有逻辑，key = 问题ID）
// 2. 清理用户问题列表缓存、全量问题列表缓存（批量清理所有条目）
    @CacheEvict(value = {"questionsDetail", "userQuestionList", "questionList"}, allEntries = true)
    public void deleteQuestion(Long questionId, UserInfoDTO user) {
        // 先查找问题是否存在
        Question question = questionRepository.findById(questionId)
                .orElseThrow(() -> new RuntimeException("问题不存在"));

        // 验证当前用户是否为问题的作者
        if (!question.getUserId().equals(user.getId())) {
            throw new RuntimeException("无权限删除该问题");
        }

        // 获取该问题下的所有回答
        List<Answer> answers = question.getAnswers();
        if (!answers.isEmpty()) {
            // 删除所有回答
            answerRepository.deleteAll(answers);
        }

        // 删除问题
        questionRepository.delete(question);
    }

    //查询用户是否对某个问题点赞


    //标记解决问题答案
    @Transactional
    @CacheEvict(value = {"questionList", "userQuestionList", "questionsDetail"}, key = "#questionId")
    public QuestionDetailDTO markAnswerAsSolved(Long questionId, Long answerId, Long userId) {
        Question question = questionRepository.findById(questionId)
                .orElseThrow(() -> new RuntimeException("问题不存在"));

        // 鉴权：检查当前用户的 ID 是否与问题的创建者 ID 一致
        if (!question.getUserId().equals(userId)) {
            throw new RuntimeException("无权限标记该问题的解决答案");
        }

        Answer answer = answerRepository.findById(answerId)
                .orElseThrow(() -> new RuntimeException("回答不存在"));

        if (!question.getAnswers().contains(answer)) {
            throw new RuntimeException("该回答不属于此问题");
        }

        question.setIsSolved(answer);
        questionRepository.save(question);

        // ========== 核心改动：替换为转换器调用 ==========
        return questionConverter.convertToDetailDTO(question, userId);
    }

    // 取消标记解决答案
    @Transactional
    @CacheEvict(value = {"questionList", "userQuestionList", "questionsDetail"}, key = "#questionId")
    public QuestionDetailDTO unmarkAnswerAsSolved(Long questionId, Long userId) {
        Question question = questionRepository.findById(questionId)
                .orElseThrow(() -> new RuntimeException("问题不存在"));

        // 鉴权：检查当前用户的 ID 是否与问题的创建者 ID 一致
        if (!question.getUserId().equals(userId)) {
            throw new RuntimeException("无权限取消标记该问题的解决答案");
        }

        question.setIsSolved(null);
        questionRepository.save(question);

        // ========== 核心改动：替换为转换器调用 ==========
        return questionConverter.convertToDetailDTO(question, userId);
    }


    @Transactional
    public void reportQuestion(Long questionId, ReasonStatus reason, String description, Long userId) {

        Question question = questionRepository.findById(questionId)
                .orElseThrow(() -> new RuntimeException("问题不存在"));

        UserInfoDTO reporter = userClientService.findById(userId)
                .orElseThrow(() -> new RuntimeException("用户不存在"));

        // 检查用户是否已经举报过该问题（只检查PENDING状态的举报）
        boolean hasReported = questionReportRepository.existsByQuestionIdAndReporterIdAndStatus(questionId, userId, ReportStatus.PENDING);
        if (hasReported) {
            throw new RuntimeException("你已举报过该问题，请勿重复提交");
        }
        QuestionReport report = new QuestionReport();
        QuestionConverter questionConverter = new QuestionConverter();
        report.setQuestion(question);
        report.setReporter(questionConverter.toEntity(reporter));
        report.setReason(reason);
        report.setDescription(description);
        report.setReportTime(java.time.LocalDateTime.now());

        questionReportRepository.save(report);

        // 增加问题的举报次数
        question.setReportCount(question.getReportCount() + 1);
        questionRepository.save(question);
    }


    @Transactional
    public void updateQuestionReport(Long reportId, ReasonStatus reason, String description, Long userId) {

        // 根据举报ID查找问题举报记录
        QuestionReport report = questionReportRepository.findById(reportId)
                .orElseThrow(() -> new RuntimeException("问题举报记录不存在"));

        // 根据用户名查找用户信息
        UserInfoDTO user = userClientService.findById(userId)
                .orElseThrow(() -> new RuntimeException("用户不存在"));

        // 验证当前用户是否为问题举报的提交者
        if (!report.getId().equals(user.getId())) {
            throw new RuntimeException("你无权修改");
        }

        // 检查问题举报状态是否为PENDING（只有PENDING状态才允许修改）
        if ("PENDING".equals(report.getStatus())) {
            // 更新举报原因和描述
            report.setReason(reason);
            report.setDescription(description);
            report.setReportTime(java.time.LocalDateTime.now());

            // 保存更新后的问题举报记录
            questionReportRepository.save(report);
        } else {
            throw new RuntimeException("该问题举报状态不允许修改");
        }
    }

    @Transactional
    public String voteQuestion(Long questionId, Boolean voteType, UserInfoDTO user) {
        // 查找问题，如果问题不存在则抛出异常
        Question question = findQuestionById(questionId);
        QuestionVote vote = new QuestionVote();
        vote.setQuestionId(question.getId());
        vote.setVoteType(voteType);
        vote.setUserId(user.getId());
        // 检查用户是否已经对该问题进行了投票
        Optional<QuestionVote> existingVote = questionVoteRepository.findByUserIdAndQuestionId(user.getId(), questionId);

        if (existingVote.isPresent()) {
            System.out.println("执行取消点赞操作");
            System.out.println("existingVote: " + existingVote.get().getId());
            return handleExistingVote(existingVote.get(), voteType);
        } else {
            System.out.println("用户未点赞过，执行点赞操作");
            return createNewVote(question, user, voteType);
        }
    }

    /**
     * 根据问题 ID 查找问题
     * @param questionId 问题 ID
     * @return 查找到的问题
     * @throws RuntimeException 如果问题不存在
     */
    private Question findQuestionById(Long questionId) {
        return questionRepository.findById(questionId)
                .orElseThrow(() -> new RuntimeException("问题不存在"));
    }


    /**
     * 记录用户的投票操作
     * @param vote 投票请求
     */
    private void logVoteAction(QuestionVote vote) {
        questionVoteRepository.save(vote);
        System.out.println("当前用户 : " + vote.getUserId() + " 执行点赞或点踩功能");
    }

    //查询用户是否对某个问题进行了点赞操作
    public Boolean hasVoted(Long questionId, Long userId) {
        System.out.println("questionId:"+questionId);
        System.out.println("userId:"+userId);
        Boolean isLike =  questionVoteRepository.existsByUserIdAndQuestionIdAndVoteType(userId, questionId,true);
        if(isLike){
            System.out.println("查询到相应点赞记录");
        }else{
            System.out.println("未查询到相应点赞记录");
        }
        return isLike;
    }

    /**
     * 处理用户已经存在的投票情况
     * @param existingVote 已存在的投票记录
     * @param voteType 新的投票类型
     * @return 操作结果信息
     */
    private String handleExistingVote(QuestionVote existingVote, Boolean voteType) {

        if (existingVote.getVoteType().equals(voteType)) {
            System.out.println("是执行取消操作");
            // 用户已进行过相同的投票操作，取消投票
            questionVoteRepository.delete(existingVote);
            return getCancelVoteMessage(voteType);
        } else {
            // 用户更改投票类型，更新投票记录
            existingVote.setVoteType(voteType);
            questionVoteRepository.save(existingVote);
            return getVoteSuccessMessage(voteType);
        }
    }

    /**
     * 获取取消投票的消息
     * @param voteType 投票类型
     * @return 取消投票的消息
     */
    private String getCancelVoteMessage(Boolean voteType) {
        if (voteType) {
            System.out.println("yes");
            return "取消点赞成功";
        } else {
            return "取消点踩成功";
        }
    }

    /**
     * 获取投票成功的消息
     * @param voteType 投票类型
     * @return 投票成功的消息
     */
    private String getVoteSuccessMessage(Boolean voteType) {
        if (voteType) {
            return "点赞成功";
        } else {
            return "点踩成功";
        }
    }

    /**
     * 创建新的投票记录
     * @param question 问题对象
     * @param user 用户对象
     * @param voteType 投票类型
     * @return 投票操作结果信息
     */
    private String createNewVote(Question question, UserInfoDTO user, Boolean voteType) {
        QuestionVote newVote = new QuestionVote();
        newVote.setUserId(user.getId());
        newVote.setQuestionId(question.getId());
        newVote.setVoteType(voteType);
        questionVoteRepository.save(newVote);
        return voteType ? "点赞操作成功" : "点踩操作成功";
    }

    //模糊搜寻问题
    public PageResponse<QuestionListResDTO> searchQuestions(String keyword, Pageable pageable,Long userId) {
        Page<Question> questions = questionRepository.searchQuestions(keyword, pageable);
        PageResponse<QuestionListResDTO> response = PageResponse.fromPage(
                questions.map(question -> QuestionListResDTO.fromQuestion(question,hasVoted(question.getId(),userId), questionImageService,countLike(question.getId())))
        );
        return response;
    }



    /**
     * 统计点赞数
     * @param questionId 问题ID
     */
    public  Integer countLike(Long questionId) {
       return  questionVoteRepository.countLikesByQuestionId(questionId);
    }


    /**
     * 收藏问题
     * @param questionId 问题ID
     * @param userId 用户ID
     */
    @Transactional
    @CacheEvict(value = "collectedQuestionList", allEntries = true)
    public void collectQuestion(Long questionId, Long userId) {
        // 1. 校验问题是否存在
        Question question = questionRepository.findById(questionId)
                .orElseThrow(() -> new RuntimeException("问题不存在"));

        // 2. 校验是否已收藏
        if (questionCollectRepository.existsByUserIdAndQuestionId(userId, questionId)) {
            throw new RuntimeException("已收藏该问题，无需重复收藏");
        }

        // 3. 创建收藏记录
        QuestionCollect collect = new QuestionCollect();
        collect.setUserId(userId);
        collect.setQuestionId(questionId);
        questionCollectRepository.save(collect);

        // 4. 可选：更新问题的收藏数（如果Question实体有collectCount字段）
        // question.setCollectCount(question.getCollectCount() + 1);
        // questionRepository.save(question);
    }

    /**
     * 取消收藏问题
     * @param id 收藏记录ID
     * @param userId 用户ID
     */
    @Transactional
    @CacheEvict(value = "collectedQuestionList", allEntries = true)
    public void cancelCollectQuestion(Long id, Long userId) {
        // 1. 校验是否已收藏
        if (!questionCollectRepository.existsByIdAndUserId(id, userId)) {
            throw new RuntimeException("未收藏该问题，无法取消");
        }

        // 2. 删除收藏记录
        questionCollectRepository.deleteByIdAndUserId(id, userId);

        // 3. 可选：更新问题的收藏数
        // Question question = questionRepository.findById(questionId).orElseThrow(() -> new RuntimeException("问题不存在"));
        // question.setCollectCount(Math.max(0, question.getCollectCount() - 1));
        // questionRepository.save(question);
    }

    /**
     * 检查用户是否收藏了某个问题
     * @param questionId 问题ID
     * @param userId 用户ID
     * @return 是否收藏
     */
    public boolean isQuestionCollected(Long questionId, Long userId) {
        if (userId == null) {
            return false; // 未登录用户默认未收藏
        }
        return questionCollectRepository.existsByUserIdAndQuestionId(userId, questionId);
    }

    /**
     * 查询用户收藏的所有问题（分页）
     * @param userId 用户ID
     * @param pageable 分页参数
     * @return 收藏的问题列表
     */
    @Cacheable(value = "collectedQuestionList", key = "#userId + '_' + #pageable.pageNumber + '_' + #pageable.pageSize")
    public PageResponse<QuestionCollectedDTO> getCollectedQuestions(Long userId, Pageable pageable) {
        Page<Question> questions = questionCollectRepository.findCollectedQuestionsByUserId(userId, pageable);
        Optional<UserInfoDTO> userInfoDTO = userClientService.findById(userId);
        AuthorDTO authorDTO = questionConverter.convertUserInfoDtoToAuthorDTO(userInfoDTO.get());
        return PageResponse.fromPage(
                questions.map(question -> QuestionCollectedDTO.fromQuestion(question,authorDTO, questionImageService))
        );
    }

    /**
     * 获取用户收藏的问题数量
     * @param userId 用户ID
     * @return 收藏数量
     */
    public long getCollectedQuestionCount(Long userId) {
        return questionCollectRepository.countByUserId(userId);
    }
}

