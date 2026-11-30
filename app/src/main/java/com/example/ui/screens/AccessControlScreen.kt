package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.UserRole
import com.example.model.Workspace
import com.example.model.WorkspaceInvite
import com.example.model.WorkspaceMember
import com.example.ui.components.RoleBadge
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.stringsFor

@Composable
fun AccessControlScreen(
    currentUserId: String,
    currentUserEmail: String,
    workspaces: List<Workspace>,
    activeWorkspace: Workspace?,
    currentRole: UserRole,
    members: List<WorkspaceMember>,
    pendingInvites: List<WorkspaceInvite>,
    language: AppLanguage,
    isBusy: Boolean,
    onSelectWorkspace: (String) -> Unit,
    onAcceptInvite: (WorkspaceInvite) -> Unit,
    onInviteMember: (email: String, role: UserRole, onDone: () -> Unit) -> Unit,
    onUpdateMemberRole: (memberUid: String, newRole: UserRole) -> Unit,
    onRemoveMember: (memberUid: String) -> Unit,
    onSyncTeamData: () -> Unit,
    onToggleLanguage: () -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = stringsFor(language)
    var inviteEmail by remember { mutableStateOf("") }
    var inviteRole by remember { mutableStateOf(UserRole.OPERATOR) }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 840.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (pendingInvites.isNotEmpty()) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = strings.pendingInvitesTitle,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            pendingInvites.forEach { invite ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = invite.workspaceName,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = "Role: ${invite.role}",
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                    }
                                    Button(
                                        onClick = { onAcceptInvite(invite) },
                                        enabled = !isBusy
                                    ) {
                                        Text(strings.acceptInvite)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Current Workspace & User Role Card
            item {
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = strings.workspaceTitle,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = activeWorkspace?.name ?: "-",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = currentUserEmail,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            RoleBadge(role = currentRole, language = language)
                        }

                        if (workspaces.size > 1) {
                            Text(
                                text = strings.switchWorkspace,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                workspaces.forEach { ws ->
                                    FilterChip(
                                        selected = ws.id == activeWorkspace?.id,
                                        onClick = { onSelectWorkspace(ws.id) },
                                        label = { Text(ws.name, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilledTonalButton(
                                onClick = onToggleLanguage,
                                modifier = Modifier.weight(1f).testTag("access_language_toggle")
                            ) {
                                Icon(Icons.Default.Translate, contentDescription = strings.languageLabel, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (language == AppLanguage.HI) "Switch to English" else "हिंदी में बदलें")
                            }
                            if (currentRole.canManageAccess && members.size > 1) {
                                OutlinedButton(
                                    onClick = onSyncTeamData,
                                    enabled = !isBusy,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Sync Access", maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }

            // Admin Invite Team Member Form
            if (currentRole.canManageAccess) {
                item {
                    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.PersonAdd, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = strings.inviteMemberTitle,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            OutlinedTextField(
                                value = inviteEmail,
                                onValueChange = { inviteEmail = it.take(120) },
                                label = { Text(strings.memberEmailHint) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("invite_email_input")
                            )
                            Text(
                                text = strings.selectRoleLabel,
                                style = MaterialTheme.typography.labelLarge
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                UserRole.entries.forEach { roleOption ->
                                    FilterChip(
                                        selected = inviteRole == roleOption,
                                        onClick = { inviteRole = roleOption },
                                        label = { Text(roleOption.name, style = MaterialTheme.typography.labelSmall) }
                                    )
                                }
                            }
                            Button(
                                onClick = {
                                    onInviteMember(inviteEmail, inviteRole) { inviteEmail = "" }
                                },
                                enabled = inviteEmail.contains("@") && !isBusy,
                                modifier = Modifier.fillMaxWidth().testTag("send_invite_button")
                            ) {
                                Text(strings.sendInvite)
                            }
                        }
                    }
                }
            }

            // Team Members Directory
            item {
                Text(
                    text = "${strings.teamMembersTitle} (${members.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            items(members, key = { it.uid }) { member ->
                val memberRole = UserRole.safeFrom(member.role)
                val isOwner = member.uid == activeWorkspace?.ownerId
                var roleMenuExpanded by remember { mutableStateOf(false) }

                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = member.displayName + if (member.uid == currentUserId) " (You)" else "",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = member.email,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (currentRole.canManageAccess && !isOwner) {
                            Box {
                                TextButton(onClick = { roleMenuExpanded = true }) {
                                    RoleBadge(role = memberRole, language = language)
                                }
                                DropdownMenu(
                                    expanded = roleMenuExpanded,
                                    onDismissRequest = { roleMenuExpanded = false }
                                ) {
                                    UserRole.entries.forEach { roleChoice ->
                                        DropdownMenuItem(
                                            text = {
                                                Text(if (language == AppLanguage.HI) roleChoice.labelHi else roleChoice.labelEn)
                                            },
                                            onClick = {
                                                roleMenuExpanded = false
                                                onUpdateMemberRole(member.uid, roleChoice)
                                            }
                                        )
                                    }
                                }
                            }
                            IconButton(onClick = { onRemoveMember(member.uid) }) {
                                Icon(
                                    imageVector = Icons.Default.DeleteOutline,
                                    contentDescription = strings.delete,
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        } else {
                            RoleBadge(role = memberRole, language = language)
                        }
                    }
                }
            }

            // Role Permissions Matrix
            item {
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.AdminPanelSettings, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = strings.rolePermissionsTitle,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        HorizontalDivider()
                        RoleMatrixRow(
                            role = UserRole.ADMIN,
                            desc = if (language == AppLanguage.HI) "पूर्ण नियंत्रण: प्रोडक्ट, स्टॉक इन/आउट, रिपोर्ट व यूजर एक्सेस" else "Full control: Products, Stock In/Out, Reports & RBAC",
                            language = language
                        )
                        RoleMatrixRow(
                            role = UserRole.MANAGER,
                            desc = if (language == AppLanguage.HI) "प्रोडक्ट बनाना/बदलना, स्टॉक इन/आउट, अलर्ट व रिपोर्ट" else "Create/Edit Products, Stock In/Out, Alerts & Reports",
                            language = language
                        )
                        RoleMatrixRow(
                            role = UserRole.OPERATOR,
                            desc = if (language == AppLanguage.HI) "केवल स्टॉक इन (परचेस बैच) व FIFO स्टॉक आउट, अलर्ट देखना" else "Stock In (Purchase Batches), FIFO Stock Out & Alerts",
                            language = language
                        )
                        RoleMatrixRow(
                            role = UserRole.VIEWER,
                            desc = if (language == AppLanguage.HI) "केवल डैशबोर्ड, स्टॉक और रिपोर्ट देखना (Read-Only)" else "Read-Only Dashboard, Stock Levels & Reports",
                            language = language
                        )
                    }
                }
            }

            item {
                OutlinedButton(
                    onClick = onSignOut,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("sign_out_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = strings.signOut)
                    Spacer(Modifier.width(8.dp))
                    Text(strings.signOut, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun RoleMatrixRow(
    role: UserRole,
    desc: String,
    language: AppLanguage
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        RoleBadge(role = role, language = language)
        Text(
            text = desc,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
    }
}
