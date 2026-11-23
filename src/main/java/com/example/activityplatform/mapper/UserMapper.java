package com.example.activityplatform.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.example.activityplatform.pojo.dto.UpdateUserProfileDTO;
import com.example.activityplatform.pojo.entity.User;
import com.example.activityplatform.pojo.vo.AdminUserListVO;
import com.example.activityplatform.pojo.vo.UserProfileVO;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

/**
 * 用户数据访问接口，提供用户表基础操作及登录所需的用户名查询。
 */
public interface UserMapper extends BaseMapper<User> {
    /**
     * 按用户 ID 查询个人资料，只返回允许公开的字段，不读取密码哈希。
     *
     * @param id 当前用户 ID
     * @return 用户个人资料；用户不存在时返回 null
     */
    @Select("SELECT id, username, nickname, avatar_url AS avatarUrl, role_code AS roleCode, status " +
            "FROM `User` WHERE id = #{id}")
    UserProfileVO selectProfileById(@Param("id") Long id);

    /**
     * 只更新请求中明确提供的当前用户资料字段。
     *
     * @param id 当前用户 ID
     * @param nickname 更新后的昵称
     * @param nicknameProvided 请求是否提供了昵称
     * @param avatarUrl 更新后的头像地址
     * @param avatarUrlProvided 请求是否提供了头像地址
     * @return 数据库实际更新的记录数
     */
    int updateProfile(@Param("id") Long id, @Param("nickname") String nickname,
                      @Param("nicknameProvided") boolean nicknameProvided,
                      @Param("avatarUrl") String avatarUrl,
                      @Param("avatarUrlProvided") boolean avatarUrlProvided);

    /**
     * 查询管理端用户列表，只投影公开资料和账号状态，不读取密码或密码哈希。
     *
     * @return 按创建时间倒序排列的用户摘要列表
     */
    @Select("SELECT id, username, nickname, avatar_url AS avatarUrl, role_code AS roleCode, " +
            "status, created_at AS createdAt FROM `User` ORDER BY created_at DESC, id DESC")
    List<AdminUserListVO> selectAdminUserList();

    /**
     * 仅在用户状态未被其他请求修改时更新账号状态。
     *
     * @param id 用户 ID
     * @param currentStatus 更新前的状态
     * @param targetStatus 目标状态
     * @return 实际更新的记录数
     */
    @Update("UPDATE `User` SET status = #{targetStatus} " +
            "WHERE id = #{id} AND status = #{currentStatus}")
    int updateUserStatus(@Param("id") Long id,
                         @Param("currentStatus") String currentStatus,
                         @Param("targetStatus") String targetStatus);

    /**
     * 根据用户名查询用户，用于登录时读取账号信息。
     *
     * @param username 登录用户名
     * @return 匹配的用户；不存在时返回 null
     */
    default User selectByUsername(String username) {
        return selectOne(Wrappers.<User>lambdaQuery()
                .eq(User::getUsername, username));
    }
}