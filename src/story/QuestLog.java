package story;

import main.GamePanel;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;

// All quests of the game. The main story quests unlock one after another; side quests open once the player
// reaches the village. Progress comes from game events (kills, chests, doors) or is read from the game state
// every frame (story flags, banked mushrooms, purchases), so debug teleports and saved data stay in sync.
public class QuestLog {
    private final Set<String> rewarded = new java.util.TreeSet<>();
    private java.util.function.BiConsumer<Integer,Integer> grant;
    public void setRewardHandler(java.util.function.BiConsumer<Integer,Integer> handler) { grant=handler; }

    private record Reward(int mushrooms,int xp) {
        String text(Properties data) {
            return mushrooms==0 ? data.getProperty("reward.xp").formatted(xp)
                    : data.getProperty("reward.message").formatted(mushrooms,xp);
        }
        static Reward read(Properties data,String id) {
            String[] parts=data.getProperty("reward."+id).split(",");
            return new Reward(Integer.parseInt(parts[0]),Integer.parseInt(parts[1]));
        }
    }

    public String rewardText(Properties data,String id) {
        return Reward.read(data,id).text(data);
    }

    private void award(String id) {
        if(definitions==null || grant==null || rewarded.contains(id) || !definitions.containsKey("reward."+id))return;
        Reward reward=Reward.read(definitions,id);
        rewarded.add(id);
        grant.accept(reward.mushrooms(),reward.xp());
        notices.add(reward.text(definitions));
    }

    public void restoreRewards(GamePanel gp) {
        var facts=gp.narrative.state;
        for(Quest q:quests.values()) {
            if(q.state==State.DONE && definitions.containsKey("reward."+q.id))rewarded.add(q.id);
        }
        if(facts.has("departure.ready"))rewarded.add(VILLAGE);
        if((facts.has("world.documents") || gp.forest.documents()) && (facts.has("world.anchor") || gp.campaign.anchorOpen()))
            rewarded.add(FOREST);
        if(facts.has("world.boss") || gp.campaign.bossCleared() || get(FOREST).state==State.DONE)rewarded.add(KING);
        if(facts.has("world.report") || gp.forest.reported())rewarded.add("core_research");
    }

    private Runnable onChange;
    public void setOnChange(Runnable listener){onChange=listener;}
    private void changed(){if(onChange!=null)onChange.run();}
    private record Stage(String id, String objective, String when) {}
    private Properties definitions;
    private Properties loaded = new Properties();
    public enum State { HIDDEN, ACTIVE, DONE }

    public static final class Quest {
        public final String id;
        public final String title;
        public final String description;
        public String objective;
        private List<Stage> stages = List.of();
        private int stage;
        public int stageIndex() { return stage; }
        public boolean staged() { return !stages.isEmpty(); }
        public final boolean main;
        public final int target;
        private final String next;
        private int progress;
        private State state = State.HIDDEN;

        Quest(String id, boolean main, String title, String description, String objective, int target, String next) {
            this.id = id;
            this.main = main;
            this.title = title;
            this.description = description;
            this.objective = objective;
            this.target = target;
            this.next = next;
        }

        public int progress() {
            return progress;
        }

        public State state() {
            return state;
        }

        public boolean counted() {
            return target > 1;
        }
    }

    public static final String WAKE_UP = "wake_up";
    public static final String BYT = "byt";
    public static final String VILLAGE = "village";
    public static final String FOREST = "forest";
    public static final String KING = "king";
    public static final String HOME = "home";
    public static final String HOARD = "hoard";
    public static final String SHOPPING = "shopping";
    public static final String GROTTO = "grotto";
    public static final String PESTS = "pests";
    public static final String CHESTS = "chests";
    public static final String ELLIS = "ellis_notes";

    private static final int HOUSES = 5;

    private final Map<String, Quest> quests = new LinkedHashMap<>();
    private final List<Quest> completed = new ArrayList<>();
    private final Set<String> visitedHouses = new HashSet<>();
    private final List<String> notices = new ArrayList<>();

    public QuestLog() {
        reset();
    }

    public void reset() {
        rewarded.clear();
        definitions = null;
        loaded = new Properties();
        quests.clear();
        completed.clear();
        visitedHouses.clear();
        notices.clear();
        main(WAKE_UP, "Legs, Then Lead",
                "You woke in an impossible forest. Something called BYT is watching, and it wants to see you move.",
                "Finish BYT's lesson: walk, shoot, take the sword, learn when to switch and clear the slimes.", 1, BYT);
        main(BYT, "The Voice",
                "BYT has watched long enough. Now it wants a closer look.",
                "Face BYT.", 1, VILLAGE);
        main(VILLAGE, ChapterText.get("quest.village.title"), ChapterText.get("quest.village.description"),
                ChapterText.get("quest.village.objective"), 1, FOREST);
        main(FOREST, "Through the Gate",
                "Past the village gate the forest goes on for days: ravines, a maze of trees, a river.",
                "Cross the forest and find the cave at its far end.", 1, KING);
        main(KING, "The Slime King",
                "Something wears a crown in that cave, sitting on everyone else's gold.",
                "Defeat the Slime King.", 1, HOME);
        main(HOME, ChapterText.get("quest.sign.title"), ChapterText.get("quest.sign.description"),
                ChapterText.get("quest.sign.objective"), 1, null);
        side("wanderer", ChapterText.get("quest.wanderer.title"), ChapterText.get("quest.wanderer.description"),
                ChapterText.get("quest.wanderer.objective"), 1);
        side(ELLIS, ChapterText.get("quest.ellis.title"), ChapterText.get("quest.ellis.description"),
                ChapterText.get("quest.ellis.objective"), 1);
        for(String id:List.of("forest_smith","forest_witch","forest_dojo","core_research"))
            side(id,ChapterText.get("quest."+id+".title"),ChapterText.get("quest."+id+".description"),ChapterText.get("quest."+id+".objective"),1);
        side(HOARD, "Mushroom Hoard",
                "The shops take mushrooms and nothing else.",
                "Carry 100 mushrooms.", 100);
        side(SHOPPING, "Something for the Road",
                "The merchant, the witch, the smith and the old sage all sell something.",
                "Buy an upgrade or a weapon in the village.", 1);
        side(GROTTO, "The Locked Grotto",
                "A door in the trees by the river, and a key lost somewhere in the forest maze.",
                "Find the key and open the grotto.", 1);
        side(PESTS, "Pest Control",
                "The forest breeds faster than it dies. Thin it out.",
                "Defeat 100 creatures in the forest.", 100);
        side(CHESTS, "Treasure Hunter",
                "Old chests lie forgotten in the far corners of the forest.",
                "Open 3 chests in the forest.", 3);
        start(WAKE_UP);
        notices.clear();
    }

    public void clear() {
        loaded = new Properties();
        quests.clear();
        completed.clear();
        visitedHouses.clear();
        notices.clear();
    }

    public void add(String id, String title, String objective) {
        if (!quests.containsKey(id)) {
            Quest quest = new Quest(id, true, title, objective, objective, 1, null);
            quest.state = State.ACTIVE;
            changed();
            quests.put(id, quest);
        }
    }

    private void main(String id, String title, String description, String objective, int target, String next) {
        quests.put(id, new Quest(id, true, title, description, objective, target, next));
    }

    private void side(String id, String title, String description, String objective, int target) {
        quests.put(id, new Quest(id, false, title, description, objective, target, null));
    }


    public void start(String id) {
        Quest quest = quests.get(id);
        if (quest != null && quest.state == State.HIDDEN) {
            quest.state = State.ACTIVE;
            changed();
            notices.add("New quest: " + quest.title);
            if (quest.progress >= quest.target) {
                finish(quest);
            }
        }
    }

    public void debugRestart(String id) {
        Quest quest = quests.get(id);
        if (quest == null) return;
        completed.remove(quest);
        quest.state = State.ACTIVE; quest.progress = 0; quest.stage = 0;
        if (quest.staged()) quest.objective = quest.stages.getFirst().objective();
        changed();
    }

    // Sets progress; completes the quest when it reaches the target. Hidden quests remember progress for later.
    public void setProgress(String id, int value) {
        Quest quest = quests.get(id);
        if (quest == null || quest.state == State.DONE || quest.staged()) {
            return;
        }
        int next=Math.max(0,Math.min(quest.target,value));
        if(next!=quest.progress){quest.progress=next;changed();}
        if (quest.progress >= quest.target && quest.state == State.ACTIVE) {
            finish(quest);
        }
    }

    public void advance(String id, int amount) {
        Quest quest = quests.get(id);
        if (quest != null) {
            setProgress(id, quest.progress + amount);
        }
    }

    public void complete(String id) {
        Quest quest = quests.get(id);
        if (quest == null || quest.state == State.DONE) {
            return;
        }
        if (quest.staged()) return;
        quest.state = State.ACTIVE;
        quest.progress = quest.target;
        finish(quest);
    }

    private void finish(Quest quest) {
        quest.state = State.DONE;
        changed();
        completed.add(0, quest);
        notices.add("Quest complete: " + quest.title);
        award(quest.id.equals(FOREST) && quest.staged() ? KING : quest.id);
        if (quest.next != null) {
            start(quest.next);
        }
        if (definitions == null && quest.id.equals(BYT)) {
            notices.add("New side quests in the journal [J]");
            for (Quest side : quests.values()) {
                if (!side.main && !side.id.equals("wanderer") && !side.id.equals(ELLIS)&&!side.id.startsWith("forest_")&&!side.id.equals("core_research")) {
                    side.state = State.ACTIVE;
                    if (side.progress >= side.target) {
                        finish(side);
                    }
                }
            }
        }
    }

    public void visitHouse(String house) {
        if(visitedHouses.add(house))changed();

    }


    public void save(Properties out) {
        for (Quest quest : quests.values()) {
            out.setProperty("quest." + quest.id, quest.state.name() + "," + quest.progress);
        }
        StringBuilder done = new StringBuilder();
        for (Quest quest : completed) {
            done.append(done.length() == 0 ? "" : ",").append(quest.id);
        }
        out.setProperty("quests.rewarded",String.join(",",rewarded));
        out.setProperty("quests.completed", done.toString());
        out.setProperty("quests.houses", String.join(",", new java.util.TreeSet<>(visitedHouses)));
    }

    public void load(Properties in) {
        reset();
        loaded = in;
        for(String id:in.getProperty("quests.rewarded","").split(","))if(!id.isBlank())rewarded.add(id);
        for (Quest quest : quests.values()) {
            restoreSaved(quest);
        }
        completed.clear();
        for (String id : in.getProperty("quests.completed", "").split(",")) {
            Quest quest = quests.get(id.trim());
            if (quest != null && quest.state == State.DONE && !completed.contains(quest)) {
                completed.add(quest);
            }
        }
        visitedHouses.clear();
        for (String house : in.getProperty("quests.houses", "").split(",")) {
            if (!house.isBlank()) {
                visitedHouses.add(house.trim());
            }
        }
        notices.clear();
    }

    private void restoreSaved(Quest quest) {
        String[] saved = loaded.getProperty("quest." + quest.id, "").split(",");
        if (saved.length != 2) {
            return;
        }
        try {
            quest.state = State.valueOf(saved[0].trim());
            quest.progress = Math.max(0, Math.min(quest.target, Integer.parseInt(saved[1].trim())));
        } catch (IllegalArgumentException e) {
        }
    }

    // Messages about started and finished quests since the last call, oldest first.
    public List<String> drainNotices() {
        List<String> out = new ArrayList<>(notices);
        notices.clear();
        return out;
    }

    public void sync(GamePanel gp) {
        if (gp.storyFlags.isPrologueTutorialCompleted() || gp.storyFlags.isPrologueBytEncounterCompleted()) complete(WAKE_UP);
        if (gp.storyFlags.isPrologueBytEncounterCompleted()) complete(BYT);
        setProgress(HOARD, gp.wallet.banked());
        int bought = gp.progression.healthUpgrades() + gp.progression.shieldUpgrades() + gp.progression.speedElixirs()
                + (gp.progression.ownsShotgun() ? 1 : 0) + (gp.progression.ownsHeavySword() ? 1 : 0);
        setProgress(SHOPPING, bought);
    }


    public Quest get(String id) {
        return quests.get(id);
    }

    public void configureStages(Properties data) {
        definitions = data;
        for (String id : data.getProperty("retiredQuests", "").split(",")) {
            Quest removed = quests.remove(id.trim()); if (removed != null) completed.remove(removed);
        }
        for (String id : data.getProperty("quests", "").split(",")) {
            id = id.trim(); if (id.isEmpty()) continue;
            String prefix = "quest." + id + ".";
            Quest old = quests.get(id);
            if (old != null && old.staged()) continue;
            Quest q = new Quest(id, Boolean.parseBoolean(data.getProperty(prefix+"main", "false")),
                    data.getProperty(prefix+"title", id), data.getProperty(prefix+"description", ""), "", 1, null);
            List<Stage> stages = new ArrayList<>();
            for (String stage : data.getProperty(prefix+"stages", "").split(",")) {
                if (stage.isBlank()) continue;
                String key = prefix + stage.trim() + ".";
                stages.add(new Stage(stage.trim(), data.getProperty(key+"objective", ""), data.getProperty(key+"when", "")));
            }
            q.stages = List.copyOf(stages); quests.put(id, q); if (old != null) completed.remove(old);
            restoreSaved(q);
            if (q.state == State.DONE && Arrays.asList(loaded.getProperty("quests.completed", "").split(",")).contains(id)) completed.add(q);
        }
    }
    public void syncStages(NarrativeState facts) {
        if (definitions == null) return;
        if(facts.has("world.documents") && facts.has("world.anchor"))award(FOREST);
        for (Quest q : quests.values()) {
            if (!q.staged() || q.state == State.DONE) continue;
            if (q.state == State.HIDDEN && facts.matches(definitions.getProperty("quest."+q.id+".start", ""))) {
                q.state=State.ACTIVE; notices.add("New quest: "+q.title);
                changed();
            }
            if (q.state != State.ACTIVE) continue;
            int previousStage=q.stage;
            while (q.stage < q.stages.size() && !q.stages.get(q.stage).when().isBlank() && facts.matches(q.stages.get(q.stage).when())) q.stage++;
            if(previousStage!=q.stage)changed();
            if (q.stage == q.stages.size()) { q.progress=1; finish(q); }
            else q.objective=q.stages.get(q.stage).objective();
        }
    }
    public List<String> checklist(String id, NarrativeState facts) {
        if(definitions==null)return List.of();
        List<String> result=new ArrayList<>();
        for(String entry:definitions.getProperty("quest."+id+".checklist", "").split(";")) {
            String[] parts=entry.split("=",2);if(parts.length==2)result.add((facts.has(parts[0])?"[x] ":"[ ] ")+parts[1]);
        }
        return result;
    }
    public String stageId(String id) {
        Quest q=get(id);
        return q==null || !q.staged() || q.stage>=q.stages.size() ? "" : q.stages.get(q.stage).id();
    }

    public boolean has(String id) {
        Quest quest = quests.get(id);
        return quest != null && quest.state == State.ACTIVE;
    }

    public List<Quest> active() {
        List<Quest> out = new ArrayList<>();
        for (Quest quest : quests.values()) {
            if (quest.state == State.ACTIVE) {
                out.add(quest);
            }
        }
        return Collections.unmodifiableList(out);
    }

    public List<Quest> completed() {
        return Collections.unmodifiableList(completed);
    }
}
