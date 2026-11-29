package org.santayn.skillcheck.repository;

import org.santayn.skillcheck.models.role.RolePermission;
import org.santayn.skillcheck.models.role.RolePermissionId;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface RolePermissionRepository extends JpaRepository<RolePermission, RolePermissionId> {

    List<RolePermission> findByIdRoleId(Integer roleId);

    List<RolePermission> findByIdPermissionId(Integer permissionId);

    boolean existsByIdRoleIdAndIdPermissionId(Integer roleId, Integer permissionId);
}
