import javax.swing.JComponent;

/** Every place on the hotbar. Keys 1 to 9 match the console menu. */
enum Place {
    FARM("Satchel", "satchel", "Your pouches", "See every pouch and its balance."),
    NEW_POUCH("New pouch", "seeds", "Plant a new pouch", "A pouch is a wallet with its own balance and history."),
    ENTRY("Journal", "journal", "Coin journal", "Record income or an expense."),
    COURIER("Courier", "cart", "Courier", "Move coins between two pouches."),
    INSPECT("Inspect", "lens", "Inspect pouch", "Balance, history, and corrections."),
    RATIONS("Rations", "bread", "Monthly rations", "Set or remove a spending budget. It tracks expenses and never blocks them."),
    QUESTS("Quests", "board", "Quest board", "Savings goals. The balance fills quest 1 first, then the next."),
    HARVEST("Harvest", "basket", "Harvest report", "Spending by category for one month."),
    TOOLSHED("Toolshed", "hammer", "Toolshed", "Export, password, animation, and sound.");

    final String label;
    final String icon;
    final String title;
    final String hint;

    Place(String label, String icon, String title, String hint) {
        this.label = label;
        this.icon = icon;
        this.title = title;
        this.hint = hint;
    }

    /** True when the screen is useless without at least one pouch. */
    boolean needsPouch() { return this != FARM && this != NEW_POUCH && this != TOOLSHED; }

    JComponent build(BursaGui game) {
        return switch (this) {
            case FARM -> new FarmScreen(game);
            case NEW_POUCH -> new NewPouchScreen(game);
            case ENTRY -> new EntryScreen(game);
            case COURIER -> new CourierScreen(game);
            case INSPECT -> new InspectScreen(game);
            case RATIONS -> new RationsScreen(game);
            case QUESTS -> new QuestScreen(game);
            case HARVEST -> new HarvestScreen(game);
            case TOOLSHED -> new ToolshedScreen(game);
        };
    }
}
