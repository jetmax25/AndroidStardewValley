package com.pickledgames.stardewvalleyguide.ui.checklists

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModelStoreOwner
import androidx.navigation.NavGraphBuilder
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.feedback.FeedbackComposer
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.itemdetail.ItemDetailStrings
import com.pickledgames.stardewvalleyguide.search.SearchEntity
import com.pickledgames.stardewvalleyguide.search.SearchKind
import com.pickledgames.stardewvalleyguide.ui.checklists.communitycenter.CommunityCenterRoutes
import com.pickledgames.stardewvalleyguide.ui.checklists.communitycenter.communityCenterDestinations
import com.pickledgames.stardewvalleyguide.ui.checklists.communitycenter.communityCenterTabDestinations
import com.pickledgames.stardewvalleyguide.ui.checklists.cooking.CookingRoutes
import com.pickledgames.stardewvalleyguide.ui.checklists.cooking.cookingDestinations
import com.pickledgames.stardewvalleyguide.ui.checklists.cooking.cookingTabDestinations
import com.pickledgames.stardewvalleyguide.ui.checklists.fishing.FishingRoutes
import com.pickledgames.stardewvalleyguide.ui.checklists.fishing.fishingDestinations
import com.pickledgames.stardewvalleyguide.ui.checklists.fishing.fishingTabDestinations
import com.pickledgames.stardewvalleyguide.ui.checklists.museum.MuseumRoutes
import com.pickledgames.stardewvalleyguide.ui.checklists.museum.museumDestinations
import com.pickledgames.stardewvalleyguide.ui.checklists.museum.museumTabDestinations
import com.pickledgames.stardewvalleyguide.search.providers.AchievementsSearchProvider
import com.pickledgames.stardewvalleyguide.search.providers.AnimalSearchProvider
import com.pickledgames.stardewvalleyguide.search.providers.BuildingsSearchProvider
import com.pickledgames.stardewvalleyguide.search.providers.CraftingSearchProvider
import com.pickledgames.stardewvalleyguide.search.providers.MachineSearchProvider
import com.pickledgames.stardewvalleyguide.search.providers.MonsterSearchProvider
import com.pickledgames.stardewvalleyguide.search.providers.QuestsSearchProvider
import com.pickledgames.stardewvalleyguide.search.providers.SecretNotesSearchProvider
import com.pickledgames.stardewvalleyguide.search.providers.SkillsSearchProvider
import com.pickledgames.stardewvalleyguide.ui.achievements.AchievementsRoutes
import com.pickledgames.stardewvalleyguide.ui.achievements.achievementsDestinations
import com.pickledgames.stardewvalleyguide.ui.achievements.achievementsTabDestinations
import com.pickledgames.stardewvalleyguide.ui.animals.AnimalsRoutes
import com.pickledgames.stardewvalleyguide.ui.buildings.BuildingsRoutes
import com.pickledgames.stardewvalleyguide.ui.crafting.CraftingRoutes
import com.pickledgames.stardewvalleyguide.ui.crafting.craftingDestinations
import com.pickledgames.stardewvalleyguide.ui.crafting.craftingTabDestinations
import com.pickledgames.stardewvalleyguide.ui.crops.CropsRoutes
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.equipment.EquipmentRoutes
import com.pickledgames.stardewvalleyguide.ui.equipment.equipmentDestinations
import com.pickledgames.stardewvalleyguide.ui.equipment.equipmentTabDestinations
import com.pickledgames.stardewvalleyguide.ui.extras.ExtrasRoutes
import com.pickledgames.stardewvalleyguide.ui.extras.FishPondsRoutes
import com.pickledgames.stardewvalleyguide.ui.extras.extrasDestinations
import com.pickledgames.stardewvalleyguide.ui.extras.extrasTabDestinations
import com.pickledgames.stardewvalleyguide.ui.extras.fishPondsDestinations
import com.pickledgames.stardewvalleyguide.ui.machines.MachinesRoutes
import com.pickledgames.stardewvalleyguide.ui.monsters.MonstersRoutes
import com.pickledgames.stardewvalleyguide.ui.monsters.monstersDestinations
import com.pickledgames.stardewvalleyguide.ui.monsters.monstersTabDestinations
import com.pickledgames.stardewvalleyguide.ui.perfection.perfectionTabDestinations
import com.pickledgames.stardewvalleyguide.ui.quests.QuestsRoutes
import com.pickledgames.stardewvalleyguide.ui.quests.questsDestinations
import com.pickledgames.stardewvalleyguide.ui.quests.questsTabDestinations
import com.pickledgames.stardewvalleyguide.ui.secretnotes.SecretNotesRoutes
import com.pickledgames.stardewvalleyguide.ui.secretnotes.secretNotesDestinations
import com.pickledgames.stardewvalleyguide.ui.secretnotes.secretNotesTabDestinations
import com.pickledgames.stardewvalleyguide.ui.shell.LocalShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellHubs
import com.pickledgames.stardewvalleyguide.ui.shell.ShellNavigator
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.skills.SkillsRoutes
import com.pickledgames.stardewvalleyguide.ui.skills.skillsDestinations
import com.pickledgames.stardewvalleyguide.ui.skills.skillsTabDestinations
import com.pickledgames.stardewvalleyguide.ui.sprites.SpriteResolver

/*
 * The Checklists feature's routes in one place (ASV-200), as iOS's `AppShellCoordinator` builds the
 * Checklists hub (`makeRootTabBarController`, lines 217–242) and its features' dependencies. The
 * shell (`ui/shell/`) calls [checklistsTabDestinations] for the Checklists tab and
 * [checklistDestinations] for every tab, and asks [ChecklistsRoutes] where an item's domain button
 * and a search result go; after this ticket no Checklists ticket edits the shell. Each feature's
 * routes live in its own file (`communitycenter/`, `museum/`, `fishing/`, `cooking/`; part B's,
 * ASV-240: `ui/crafting/`, `ui/quests/`, `ui/secretnotes/`, `ui/extras/` for Books, Raccoon Requests
 * and Fish Ponds; ASV-300: `ui/monsters/`, `ui/perfection/`, `ui/skills/`, `ui/achievements/`,
 * `ui/equipment/`), so the features build in parallel. Until its ticket lands, each route shows the
 * shell's Coming soon screen naming its feature. Every argument is URL-encoded ([Uri.encode]).
 */

/**
 * What the Checklists screens get from the shell, as iOS's `communityCenterDeps` / `museumDeps` /
 * `fishingDeps` / `cookingDeps`: the farms and their progress ([farmStore]), the game tables
 * ([guideData]), each list's saved Sort & filter choices ([listDisplayOptions]), the drawable for an
 * iOS imageset name ([sprite]), the item detail pushed on the opener's tab ([openItem]), and any
 * other route pushed on the shell ([push]: a route built by a feature's route file), and the back-stack
 * entry of a route or nested graph ([backStackEntry], ASV-252: where a group of screens keeps what it
 * shares; null when the route is not on the back stack, or outside the shell).
 *
 * [feedback] is the shell's feedback composer (ASV-352, as ASV-351's villager pages): the fish, museum, dish and bundle
 * pages send their bar's **Report** through it ("Fish: Albacore"). Null only in a host with no shell (most screen
 * tests): those pages then draw no Report button.
 */
@Immutable
class ChecklistsDependencies(
    val farmStore: FarmStore,
    val guideData: GuideData,
    val listDisplayOptions: ListDisplayOptionsStore,
    val sprite: (iosName: String?) -> Int,
    val openItem: (id: String) -> Unit,
    val push: (route: String) -> Unit,
    val backStackEntry: (route: String) -> ViewModelStoreOwner? = { null },
    val feedback: FeedbackComposer? = null,
)

/**
 * The [ChecklistsDependencies] of a Checklists screen on [tab]: the [LocalShellEnvironment]'s farms
 * and tables, the app's list options store, [SpriteResolver], [navigator]'s item detail bound to
 * [tab] and its generic push. Read inside a destination, so only an opened screen needs a shell
 * environment.
 */
@Composable
fun rememberChecklistsDependencies(tab: ShellTab, navigator: ShellNavigator): ChecklistsDependencies {
    val environment = LocalShellEnvironment.current
    val context = LocalContext.current.applicationContext
    return remember(environment, context, tab, navigator) {
        ChecklistsDependencies(
            farmStore = environment.farmStore,
            guideData = environment.guideData,
            listDisplayOptions = ListDisplayOptionsStore.create(context),
            sprite = spriteLookup(context),
            openItem = { id -> navigator.openItem(tab, id) },
            push = navigator::push,
            backStackEntry = navigator::backStackEntry,
            feedback = environment.feedback,
        )
    }
}

private fun spriteLookup(context: Context): (String?) -> Int = { name -> SpriteResolver.resolve(context, name) }

/** How a Checklists screen gets its [ChecklistsDependencies]: called inside the screen's destination. */
typealias ChecklistsDependenciesProvider = @Composable (ShellTab) -> ChecklistsDependencies

/**
 * The Checklists hub's 14 rows, in iOS order (`ShellHubs.checklists`, iOS lines 217–242), each with
 * its route `tab/Checklists/<slug>` on the Checklists tab.
 */
enum class ChecklistsHubRoute(val slug: String) {
    CommunityCenter("communityCenter"),
    Museum("museum"),
    Quests("quests"),
    SecretNotes("secretNotes"),
    Raccoon("raccoon"),
    Fishing("fishing"),
    Cooking("cooking"),
    Monsters("monsters"),
    Crafting("crafting"),
    Books("books"),
    Perfection("perfection"),
    Skills("skills"),
    Achievements("achievements"),
    Equipment("equipment");

    /** The row's route, on the Checklists tab. */
    val route: String get() = "${ShellTab.Checklists.route}/$slug"

    /** The hub row's title, which the placeholder names: the row's own words in [ShellHubs]. */
    val title: String get() = ShellHubs.checklists[ordinal].title
}

/** The route row [row] of the Checklists hub opens, or null for a row the hub does not have. */
fun checklistsHubRowRoute(row: Int): String? = ChecklistsHubRoute.entries.getOrNull(row)?.route

/**
 * The Checklists tab's own destinations, on that tab's graph only: the 14 hub rows
 * ([ChecklistsHubRoute]). Community Center, Museum, Fishing and Cooking (ASV-200), and Quests, Secret
 * Notes, Raccoon Requests, Crafting and Books (ASV-240) are registered by their feature's route file,
 * with that feature's Checklists-only pages (the shopping list, a special orders board, a raccoon
 * request, the crafting materials; since ASV-443 the shopping list is also an every-tab route,
 * [CommunityCenterRoutes.perTabShopping], registered on the other tabs by [communityCenterDestinations]);
 * Books and Raccoon Requests share `ui/extras/ExtrasRoutes.kt`, which
 * registers both rows once. ASV-300: Monsters, Perfection, Skills, Achievements and Equipment, likewise with
 * their Checklists-only pages (Kill goals and the monster list, the Stardrops and Shipping lists, Mastery,
 * an equipment collection, row and the weapon comparison). Exhaustive: a new row does not compile unrouted.
 */
fun NavGraphBuilder.checklistsTabDestinations(deps: ChecklistsDependenciesProvider) {
    ChecklistsHubRoute.entries.forEach { row ->
        when (row) {
            ChecklistsHubRoute.CommunityCenter -> communityCenterTabDestinations(deps)
            ChecklistsHubRoute.Museum -> museumTabDestinations(deps)
            ChecklistsHubRoute.Fishing -> fishingTabDestinations(deps)
            ChecklistsHubRoute.Cooking -> cookingTabDestinations(deps)
            ChecklistsHubRoute.Quests -> questsTabDestinations(deps)
            ChecklistsHubRoute.SecretNotes -> secretNotesTabDestinations(deps)
            ChecklistsHubRoute.Crafting -> craftingTabDestinations(deps)
            ChecklistsHubRoute.Books -> extrasTabDestinations(deps)
            ChecklistsHubRoute.Raccoon -> Unit // registered with Books by extrasTabDestinations
            ChecklistsHubRoute.Monsters -> monstersTabDestinations(deps)
            ChecklistsHubRoute.Perfection -> perfectionTabDestinations(deps)
            ChecklistsHubRoute.Skills -> skillsTabDestinations(deps)
            ChecklistsHubRoute.Achievements -> achievementsTabDestinations(deps)
            ChecklistsHubRoute.Equipment -> equipmentTabDestinations(deps)
        }
    }
}

/**
 * The Checklists detail pages, on **every** tab's graph, because an item's domain button, a search
 * result or Today opens them from any tab and pushes them there, as iOS pushes on the opener's
 * navigation stack. Each route is registered once per graph and must stay so: Navigation 2.10.2
 * keeps the **last** registration of a duplicate route.
 *
 * - `bundle/{name}` and `bundle-record/{name}` ([communityCenterDestinations]), `museum/{id}` ([museumDestinations]),
 *   `fish/{id}` and, on every tab but Checklists (whose hub row owns that route), the Fishing list
 *   `fishing` ([fishingDestinations], ASV-217), `dish/{id}` ([cookingDestinations]).
 * - ASV-240: `crafting/{id}` ([craftingDestinations]), `quest/{id}` ([questsDestinations]),
 *   `secretNote/{id}` ([secretNotesDestinations]), `book/{id}` ([extrasDestinations]), and
 *   `fishPonds`, `fishPonds/list/{kind}`, `fishPonds/pond/{id}` ([fishPondsDestinations]; `fishPonds`
 *   is the Farm hub row's destination). None equals a Checklists hub row's route.
 * - ASV-300: `monster/{id}` ([monstersDestinations]), `skill/{id}` ([skillsDestinations]),
 *   `achievement/{id}` ([achievementsDestinations]), `equipment/item/{itemId}` ([equipmentDestinations]).
 *   Perfection has no every-tab page.
 * - ASV-330: on every tab but Checklists (whose own graph registers each already), the pages an every-tab page's
 *   fallback list pushes on its own tab: a special orders board `quests/orders/{board}` ([questsDestinations]), the
 *   "Ingredients I have" picker `crafting/materials` ([craftingDestinations]), the Museum list `museum`
 *   ([museumDestinations], for Secret Notes' "Museum" row) and (ASV-443) the shopping list `communityCenter/shopping`
 *   ([communityCenterDestinations], [CommunityCenterRoutes.perTabShopping], for the Community Center list's shopping
 *   row).
 */
fun NavGraphBuilder.checklistDestinations(tab: ShellTab, deps: ChecklistsDependenciesProvider) {
    communityCenterDestinations(tab, deps)
    museumDestinations(tab, deps)
    fishingDestinations(tab, deps)
    cookingDestinations(tab, deps)
    craftingDestinations(tab, deps)
    questsDestinations(tab, deps)
    secretNotesDestinations(tab, deps)
    extrasDestinations(tab, deps)
    fishPondsDestinations(tab, deps)
    monstersDestinations(tab, deps)
    skillsDestinations(tab, deps)
    achievementsDestinations(tab, deps)
    equipmentDestinations(tab, deps)
}

/** Where the shell's links into the Checklists features go. */
object ChecklistsRoutes {

    /** The Fish Ponds screen, on [tab] ([FishPondsRoutes.hub]). */
    fun fishPonds(tab: ShellTab): String = FishPondsRoutes.hub(tab)

    /**
     * The item screen's "<Domain> details" button (iOS `domainDetail(for:on:)`,
     * `AppShellCoordinator.swift:2380-2400`) for [itemId] on [tab]: [title] is the domain name
     * ("Fishing") or the button's title ("Fishing details"). Fishing opens `fish/{itemId}` (a
     * `Fish.json` id equals its item id), Cooking `dish/{itemId}` (a `Recipes.json` id equals its item
     * id), Museum `museum/{itemId}` (the museum detail resolves an item id to its first `Museum.json`
     * row, iOS `2397`), Books `book/{Books.json id}` for the book whose `itemId` is the item
     * ([ExtrasRoutes.bookId], iOS `2406-2411`). Equipment (ASV-300) `equipment/item/{itemId}`, whose page
     * resolves the item to its row (iOS `2400-2405`, `rowID(forItem:)`). Crops (ASV-400) `crop/{itemId}`, the crop
     * page (iOS `2388-2391`; no fruit-tree domain: iOS checks crops only). Null for any other domain, or an item that
     * is no book's, which opens Coming soon until its sprint.
     */
    fun domainRoute(tab: ShellTab, title: String, itemId: String): String? =
        when (title.removeSuffix(ItemDetailStrings.domainDetails(""))) {
            ItemDetailStrings.DOMAIN_FISHING -> FishingRoutes.fish(tab, itemId)
            ItemDetailStrings.DOMAIN_COOKING -> CookingRoutes.dish(tab, itemId)
            ItemDetailStrings.DOMAIN_MUSEUM -> MuseumRoutes.museum(tab, itemId)
            ItemDetailStrings.DOMAIN_BOOKS -> ExtrasRoutes.bookId(itemId)?.let { ExtrasRoutes.book(tab, it) }
            ItemDetailStrings.DOMAIN_EQUIPMENT -> EquipmentRoutes.item(tab, itemId)
            ItemDetailStrings.DOMAIN_CROPS -> CropsRoutes.crop(tab, itemId)
            else -> null
        }

    /**
     * Where a search result with no item id opens on [tab] (iOS `openSearchResult(_:on:)`,
     * `AppShellCoordinator.swift:2150-2154`): a bundle its standard record by name (`bundle-record/{name}`,
     * ASV-265, on any farm), a museum entry (a lost book)
     * its page by its `Museum.json` row id (the entity id `museum:<rowId>`). ASV-240 (iOS
     * `2180-2203`): a crafting recipe its detail, a quest or special order its page, a secret note its
     * page, each by the id its search provider put in the entity id. ASV-300 (iOS `2155-2160`,
     * `2204-2222`): a monster, a skill or a profession, an achievement its page, by the entity id's tail
     * as is (a profession's `profession.<id>`, which the skill page resolves to its skill); an id without
     * its kind's prefix goes to the page whole. For an id the tables do not hold, iOS falls back to the
     * feature's root: the every-tab achievement page draws the Achievements list on [tab] (ASV-311), and
     * the monster and skill pages show their own empty state (their roots are Checklists-only routes here).
     * ASV-400 (iOS `2168-2191`): a machine `machine/{id}`, an animal `animal/{typeId}` and a building upgrade
     * `upgrade/{<kind>:<id>}`, each by the entity id without its provider's `ID_PREFIX`; an id the tables do not hold
     * is the page's own empty state. Null for every other kind.
     */
    fun searchRoute(entity: SearchEntity, tab: ShellTab): String? = when (entity.kind) {
        // BUNDLE, MUSEUM (with no item id; one with an item id opens the item before this is asked), MONSTER,
        // SKILL, ACHIEVEMENT, MACHINE, ANIMAL and UPGRADE must never return null: `SearchRouting.comingSoonFeature` is null for them, so a
        // null here would crash `SearchRouting.destination`'s checkNotNull.
        // ASV-265: the standard record on any farm, as iOS `makeBundleDetail(name:)`.
        SearchKind.BUNDLE -> CommunityCenterRoutes.standardBundle(tab, entity.title)
        SearchKind.MUSEUM -> if (entity.itemId == null) {
            MuseumRoutes.museum(tab, entity.id.removePrefix("${SearchKind.MUSEUM.rawValue}:"))
        } else {
            null
        }
        SearchKind.CRAFTING -> CraftingSearchProvider.recipeId(entity.id)?.let { CraftingRoutes.recipe(tab, it) }
        SearchKind.QUEST -> QuestsSearchProvider.questId(entity.id)?.let { QuestsRoutes.quest(tab, it) }
        SearchKind.SECRET_NOTE -> SecretNotesSearchProvider.noteId(entity.id)?.let { SecretNotesRoutes.note(tab, it) }
        SearchKind.MONSTER -> MonstersRoutes.monster(tab, entity.id.removePrefix(MonsterSearchProvider.ID_PREFIX))
        SearchKind.SKILL -> SkillsRoutes.skill(tab, entity.id.removePrefix(SkillsSearchProvider.ID_PREFIX))
        SearchKind.ACHIEVEMENT ->
            AchievementsRoutes.achievement(tab, entity.id.removePrefix(AchievementsSearchProvider.ID_PREFIX))
        SearchKind.MACHINE -> MachinesRoutes.machine(tab, entity.id.removePrefix(MachineSearchProvider.ID_PREFIX))
        SearchKind.ANIMAL -> AnimalsRoutes.animal(tab, entity.id.removePrefix(AnimalSearchProvider.ID_PREFIX))
        SearchKind.UPGRADE -> BuildingsRoutes.upgrade(tab, entity.id.removePrefix(BuildingsSearchProvider.ID_PREFIX))
        else -> null
    }
}
