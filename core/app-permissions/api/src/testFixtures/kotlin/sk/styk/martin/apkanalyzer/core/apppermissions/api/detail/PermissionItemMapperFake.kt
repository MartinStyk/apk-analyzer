package sk.styk.martin.apkanalyzer.core.apppermissions.api.detail

import sk.styk.martin.apkanalyzer.core.apps.api.model.AppDetail
import sk.styk.martin.apkanalyzer.core.apps.api.permissions.Permission
import sk.styk.martin.apkanalyzer.core.apps.api.permissions.UsedPermission
import sk.styk.martin.apkanalyzer.core.common.model.PackageName

class PermissionItemMapperFake(private val requested: List<PermissionItem> = emptyList(), private val defined: List<PermissionItem> = emptyList()) :
    PermissionItemMapper {

    override fun requested(detail: AppDetail): List<PermissionItem> = requested

    override fun defined(detail: AppDetail): List<PermissionItem> = defined

    override fun recordedRequested(permissions: List<UsedPermission>, analysedPackage: PackageName): List<PermissionItem> = requested

    override fun recordedDefined(permissions: List<Permission>, analysedPackage: PackageName): List<PermissionItem> = defined
}
