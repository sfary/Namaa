# 04 — Navigation Map and Screens

## Top-level
```
App start → (App lock if enabled) → Main scaffold
Bottom navigation (5):  Home | Finance | Planner | Calendar | More
More:  Notes · Goals · Projects · Documents · Assets · Reports & Reviews · Settings · About
Quick-add (Home): Expense · Income · Transfer · Task · Note · Event
```
Notifications deep-link into the relevant detail screen through the `namaa://` URI pattern handled by `MainActivity`.

## Route inventory
| Module | Routes |
|--------|--------|
| Home | `home`, `home/customize` |
| Notes | `notes` (tabs: All, Journal, Pinned, Archive, Trash; folder & tag filters; search), `notes/edit/{id}` (id 0 = new), `notes/folders`, `notes/tags` |
| Finance | `finance` (overview: accounts, month summary, budgets, upcoming), `finance/transactions` (filters, search), `finance/transaction/{id}?type=`, `finance/accounts`, `finance/account/{id}` (detail + history), `finance/account/edit/{id}`, `finance/categories`, `finance/budgets`, `finance/budget/edit/{id}`, `finance/recurring`, `finance/recurring/edit/{id}`, `finance/debts`, `finance/debt/{id}`, `finance/debt/edit/{id}`, `finance/networth`, `finance/reports` |
| Goals | `goals`, `goal/{id}` (overview, milestones, tasks, finance, notes & documents, history), `goal/edit/{id}` |
| Planner | `planner` (tabs: Today, Upcoming, All, Done, Habits), `task/edit/{id}?parent=&goal=&project=`, `habit/{id}` (stats), `habit/edit/{id}` |
| Calendar | `calendar` (Month / Week / Day modes), `event/edit/{id}?date=`, `reminder/edit/{id}` |
| Projects | `projects`, `project/{id}` (overview, tasks, milestones, budget & expenses, risks, notes & files, history), `project/edit/{id}`, `risk/edit/{id}?project=` |
| Documents | `documents` (category filter, expiring), `document/{id}`, `document/edit/{id}` |
| Assets | `assets`, `asset/{id}` (details, maintenance, documents, cost), `asset/edit/{id}`, `maintenance/edit/{id}?asset=` |
| Reports | `reports` (Finance, Goals, Tasks, Habits, Projects, Assets, Obligations, Achievements), `reviews`, `review/{type}/{start}` |
| Settings | `settings`, `settings/language`, `settings/security`, `settings/pin`, `settings/notifications`, `settings/backup`, `settings/restore`, `settings/export`, `settings/storage`, `about` |
| Lock | `lock` overlay (not in back stack) |

## Screen pattern
* List screens: top app bar with search/filter, `LazyColumn` of cards, empty state with explanation + primary action, FAB for create.
* Detail screens: header summary card, section cards or tabs, overflow menu (edit, delete with confirmation).
* Editor screens: scrollable form, validation messages under fields, Save in the app bar; unsaved-changes guard (notes save automatically instead).
* Pickers: Material 3 date/time pickers; currency picker with search; entity link picker (searchable list across modules).
