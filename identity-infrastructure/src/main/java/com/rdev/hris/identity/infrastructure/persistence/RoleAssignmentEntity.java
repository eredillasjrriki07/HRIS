package com.rdev.hris.identity.infrastructure.persistence;

import com.rdev.hris.identity.domain.role.RoleAssignment;
import com.rdev.hris.identity.domain.role.Scope;
import com.rdev.hris.identity.domain.role.ScopeType;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.util.UUID;

@Entity
@Table(schema = "identity", name = "identity_user_role_assignment")
class RoleAssignmentEntity {

    @Id
    UUID id;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    UserEntity user;
    UUID roleId;
    @Enumerated(EnumType.STRING)
    ScopeType scopeType;
    String scopeValue;

    static RoleAssignmentEntity of(UserEntity user, RoleAssignment assignment) {
        RoleAssignmentEntity entity = new RoleAssignmentEntity();
        entity.id = assignment.id();
        entity.user = user;
        entity.roleId = assignment.roleId();
        entity.scopeType = assignment.scope().type();
        entity.scopeValue = assignment.scope().value();
        return entity;
    }

    RoleAssignment toDomain() {
        return new RoleAssignment(id, user.id, roleId, new Scope(scopeType, scopeValue));
    }
}
