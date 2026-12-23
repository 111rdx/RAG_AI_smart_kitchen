package com.ruoyi.supply;

import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.common.utils.SecurityUtils;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

/** 部门与岗位均从已认证的后台主体读取，客户端不得指定租户、申请人或审批人。 */
public record SupplyActor(long deptId, long id, String name, String scope, List<String> permissions) {
    private static final List<String> GRANTS = List.of("VIEW", "EDIT", "APPLY", "PURCHASE", "RD", "PUBLISH");

    public static SupplyActor current() {
        var login = SecurityUtils.getLoginUser();
        Long dept = login.getDeptId();
        if (dept == null || dept <= 0 || login.getUserId() == null || login.getUser() == null)
            throw new ServiceException("请先为后台账号分配所属部门", 403);
        var user = login.getUser();
        Set<String> roles = user.getRoles() == null ? Set.of() : user.getRoles().stream()
                .filter(r -> "0".equals(r.getStatus())).map(r -> r.getRoleKey()).collect(Collectors.toSet());
        var permissions = GRANTS.stream().filter(grant -> {
            String key = grant.toLowerCase(Locale.ROOT);
            return SecurityUtils.isAdmin(login.getUserId()) || roles.contains("supply_" + key)
                    || (login.getPermissions() != null && SecurityUtils.hasPermi(login.getPermissions(), "supply:" + key));
        }).toList();
        if (permissions.isEmpty()) throw new ServiceException("当前账号未分配供应链岗位", 403);
        String scope = user.getDept() == null ? null : user.getDept().getDeptName();
        return new SupplyActor(dept, login.getUserId(), login.getUsername(),
                scope == null || scope.isBlank() ? "部门 " + dept : scope, permissions);
    }

    public void require(String grant) {
        if (!permissions.contains(grant)) throw new ServiceException("当前岗位无权执行此操作", 403);
    }
}
