package com.saas.exam.domain.po;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.extension.handlers.JacksonTypeHandler;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;

import java.io.Serializable;
import java.util.List;

/**
 * 题目详情（选项、答案、解析）。
 */
@Data
@EqualsAndHashCode(callSuper = false)
@Accessors(chain = true)
@TableName(value = "question_detail", autoResultMap = true)
public class QuestionDetail implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.INPUT)
    private Long id;

    /** 选项（JSON 数组） */
    @TableField(typeHandler = JacksonTypeHandler.class)
    private List<String> options;

    /** 正确答案（多选用逗号分隔；判断 1=正确） */
    private String answer;

    /** 解析 */
    private String analysis;
}
