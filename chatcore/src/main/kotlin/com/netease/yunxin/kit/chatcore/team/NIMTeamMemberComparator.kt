/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.chatcore.team

import com.netease.nimlib.sdk.v2.team.enums.V2NIMTeamMemberRole
import com.netease.nimlib.sdk.v2.team.model.V2NIMTeamMember

/**
 * Group member sorting.
 *
 * ## Rules (Align old project `TeamUtils.teamManagerComparator()`)
 *
 * Evidence: `android/teamkit-ui/.../utils/TeamUtils.java:175-209`
 *
 * 1. **Role priority**: Group owner → Administrator → Ordinary member;
 * 2. **Within the same role, press `joinTime` in ascending order** (earliest to join the group first);
 * 3. No nicknames, no pinyin, **no grouping, no index** (user 2026-12-09 specified "remove index function").
 *
 * ## Differences from the old project (intentional improvements, not omissions)
 *
 * The underlying branch of the old project `compareRoles` is `else return 1`:
 *
 * ```java
 * private static int compareRoles(role1, role2) {
 *   if (role1 == role2) return 0;
 *   else if (role1 == OWNER) return -1;
 *   else if (role2 == OWNER) return 1;
 *   else if (role1 == MANAGER) return -1;
 *   else return 1; // ← Return 1 when neither side is OWNER/MANAGER
 * }
 * ```
 *
 * This does not satisfy the antisymmetry of Comparator: when role1 = role2 = unknown role,
 * Both `compare(a,b)` and `compare(b,a)` return 1 (this is only because the previous `role1 == role2`
 * Returning 0 early is not exposed).Currently, there are only three types of SDK: OWNER / MANAGER / NORMAL.
 * It is not actually possible to step on it; however, after switching to an explicit weight table, the behavior is confirmed, and future SDK additions to roles will not cause silent errors.
 */
object NIMTeamMemberComparator : Comparator<V2NIMTeamMember> {

    override fun compare(a: V2NIMTeamMember?, b: V2NIMTeamMember?): Int {
        if (a === b) return 0
        if (a == null) return 1
        if (b == null) return -1

        val byRole = roleWeight(a).compareTo(roleWeight(b))
        if (byRole != 0) return byRole
        return a.joinTime.compareTo(b.joinTime)
    }

    /**
     * The smaller the role weight, the higher it is.
     *
     * Use enums for direct comparison instead of `name` strings: string matching will silently fail when obfuscated or the SDK changes the enum name.
     */
    fun roleWeight(member: V2NIMTeamMember): Int = when (member.memberRole) {
        V2NIMTeamMemberRole.V2NIM_TEAM_MEMBER_ROLE_OWNER -> 0
        V2NIMTeamMemberRole.V2NIM_TEAM_MEMBER_ROLE_MANAGER -> 1
        V2NIMTeamMemberRole.V2NIM_TEAM_MEMBER_ROLE_NORMAL -> 2
        // Unknown characters are ranked after regular members
        else -> 3
    }
}
