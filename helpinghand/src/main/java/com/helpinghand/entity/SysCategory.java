package com.helpinghand.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

/**
 * 任务分类。
 */
@Data
@TableName("sys_category")
public class SysCategory {

    @TableId(type = IdType.AUTO)
    private Integer id;

    private String name;

    private String icon;

    private String color;

    private String bg;

    private Integer sortNo;

    private String description;

    /** 分类下的任务数量（非数据库字段） */
    @TableField(exist = false)
    private Long count;
}
