package moe.megurine.music.music

enum class ProfileSection(val title: String) {
    Albums("专辑库"),
    Favorites("收藏"),
    Playlists("歌单"),
    FollowedArtists("关注歌手"),
}

data class ProfileSectionItem(
    val section: ProfileSection,
    val visible: Boolean,
)

val DEFAULT_PROFILE_LAYOUT: List<ProfileSectionItem> =
    ProfileSection.entries.map { ProfileSectionItem(it, true) }
