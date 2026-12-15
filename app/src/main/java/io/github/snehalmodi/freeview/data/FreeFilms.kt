package io.github.snehalmodi.freeview.data

/**
 * Full films that are free and legal to watch, streamed from the Internet Archive.
 *
 * This is a short hand-checked list, not an open search, because anyone can upload to the Archive and not every
 * upload there is legal. A film is added only if Wikidata or the Archive page marks it as public domain or
 * Creative Commons, and the old films were all released in 1964 or earlier, because India protects a film
 * for 60 years after its release.
 */
data class FreeFilm(
    val tmdbId: Int,
    val title: String,
    val year: Int,
    val about: String,
    val licence: String,
    private val item: String,
    private val file: String,
) {
    val videoUrl get() = "https://archive.org/download/$item/$file"
    val pageUrl get() = "https://archive.org/details/$item"
    val imageUrl get() = "https://archive.org/services/img/$item"
}

private const val PUBLIC_DOMAIN = "Public domain"
private const val BLENDER = "Creative Commons, Blender Foundation"

val FREE_FILMS = listOf(
    FreeFilm(3085, "His Girl Friday", 1940, "A newspaper editor tries to win back his best reporter, who is also his ex-wife.", PUBLIC_DOMAIN, "his_girl_friday", "his_girl_friday.mp4"),
    FreeFilm(961, "The General", 1926, "Buster Keaton chases his stolen train across enemy lines. Silent comedy.", PUBLIC_DOMAIN, "The_General_Buster_Keaton", "The_General.mp4"),
    FreeFilm(21159, "The Last Man on Earth", 1964, "Vincent Price is the only survivor of a plague that turned everyone else into vampires.", PUBLIC_DOMAIN, "TheLastManOnEarth_72", "the_last_man_on_earth.mp4"),
    FreeFilm(10378, "Big Buck Bunny", 2008, "A gentle giant rabbit gets even with three bullies. Animated short.", BLENDER, "BigBuckBunny1280x720Stereo", "big_buck_bunny_720_stereo.mp4"),
    FreeFilm(16093, "Carnival of Souls", 1962, "After a car crash, a church organist is drawn to an empty carnival.", PUBLIC_DOMAIN, "CarnivalofSouls", "CarnivalOfSouls.mp4"),
    FreeFilm(15856, "House on Haunted Hill", 1959, "A millionaire offers five guests a fortune to spend one night in a haunted house.", PUBLIC_DOMAIN, "The_House_On_Haunted_Hill", "The_House_On_Haunted_Hill.mp4"),
    FreeFilm(20246, "The Stranger", 1946, "An investigator hunts a war criminal hiding in a small town. Directed by Orson Welles.", PUBLIC_DOMAIN, "TheStranger_0", "The_Stranger.mp4"),
    FreeFilm(24452, "The Little Shop of Horrors", 1960, "A clumsy flower shop worker grows a plant that eats people.", PUBLIC_DOMAIN, "The_Little_Shop_of_Horrors.mpeg", "The_Little_Shop_of_Horrors.mp4"),
    FreeFilm(13562, "My Man Godfrey", 1936, "A rich family hires a homeless man as their butler.", PUBLIC_DOMAIN, "MyManGodfrey1936", "MyManGodfrey1936.mp4"),
    FreeFilm(20367, "Detour", 1945, "A hitchhiking piano player has the worst luck in film noir.", PUBLIC_DOMAIN, "Detour", "Detour.mp4"),
    FreeFilm(17058, "Scarlet Street", 1945, "A lonely cashier falls for a woman who only wants his money.", PUBLIC_DOMAIN, "ScarletStreet", "Scarlet_Street.mp4"),
    FreeFilm(41462, "The Hitch-Hiker", 1953, "Two friends on a fishing trip pick up a killer.", PUBLIC_DOMAIN, "Hitch_Hiker", "Hitch-Hiker.mp4"),
    FreeFilm(234, "The Cabinet of Dr. Caligari", 1920, "A hypnotist uses a sleepwalker to commit murders. Silent horror.", PUBLIC_DOMAIN, "DasKabinettdesDoktorCaligariTheCabinetofDrCaligari", "The_Cabinet_of_Dr._Caligari_512kb.mp4"),
    FreeFilm(643, "Battleship Potemkin", 1925, "Sailors rise up against their officers. Silent classic.", PUBLIC_DOMAIN, "BattleshipPotemkin", "Battleship_Potemkin_512kb.mp4"),
    FreeFilm(2981, "The Lost World", 1925, "Explorers find living dinosaurs. Silent adventure.", PUBLIC_DOMAIN, "lost_world", "lost_world.mp4"),
    FreeFilm(9761, "Elephants Dream", 2006, "Two men walk through a strange giant machine. Animated short.", BLENDER, "ElephantsDream", "ed_hd.mp4"),
)

fun freeFilm(tmdbId: Int): FreeFilm? = FREE_FILMS.find { it.tmdbId == tmdbId }
