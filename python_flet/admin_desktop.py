import os
import threading
import time
import flet as ft
import shared_db as db

NAVY = "#1E2D52"
NAVY_DEEP = "#131D38"
BLUE = "#2274B8"
GOLD = "#D99B4E"
BG = "#F4F7FB"
EMERALD = "#10B981"
CORAL = "#EF4444"
VIOLET = "#7C3AED"


def main(page: ft.Page):
    db.init_db()
    page.title = "PatchNote Admin — Панель управления КазНУ"
    page.window.width = 1280
    page.window.height = 800
    page.bgcolor = BG
    page.theme_mode = ft.ThemeMode.LIGHT
    page.padding = 0

    crest_path = os.path.join(os.path.dirname(os.path.abspath(__file__)), "казну.png")
    state = {"admin_email": None, "section": 0}
    root = ft.Column(expand=True, spacing=0)

    def show_toast(msg: str):
        page.snack_bar = ft.SnackBar(ft.Text(msg))
        page.snack_bar.open = True
        page.update()

    def kpi_card(label: str, val: str, color: str) -> ft.Container:
        return ft.Container(
            bgcolor="white",
            border_radius=14,
            padding=16,
            width=220,
            content=ft.Column([
                ft.Container(width=32, height=4, bgcolor=color, border_radius=4),
                ft.Text(val, size=24, weight=ft.FontWeight.BOLD, color=color),
                ft.Text(label, size=12, color="#53607A"),
            ], spacing=6),
        )

    def render_auth_gate():
        email_tf = ft.TextField(
            label="Email Администратора (Создателя)",
            hint_text=db.CREATOR_ADMIN_EMAIL,
            width=360,
        )

        def enter_admin(_):
            entered = (email_tf.value or "").strip().lower()
            if entered != db.CREATOR_ADMIN_EMAIL:
                show_toast("Доступ запрещён: панель Администратора закреплена исключительно за создателем системы.")
                return
            db.register_or_login_user(entered, "Администратор КазНУ (Создатель)")
            state["admin_email"] = entered
            render()

        root.controls.append(
            ft.Container(
                expand=True,
                bgcolor=NAVY,
                content=ft.Column(
                    alignment=ft.MainAxisAlignment.CENTER,
                    horizontal_alignment=ft.CrossAxisAlignment.CENTER,
                    spacing=16,
                    controls=[
                        ft.Image(src=crest_path, width=96, height=96, fit=ft.ImageFit.CONTAIN),
                        ft.Text("PatchNote Admin — КазНУ", size=26, weight=ft.FontWeight.BOLD, color="white"),
                        ft.Container(
                            bgcolor="white",
                            border_radius=16,
                            padding=24,
                            width=420,
                            content=ft.Column(
                                spacing=12,
                                controls=[
                                    ft.Text("Вход Администратора", size=18, weight=ft.FontWeight.BOLD, color=NAVY),
                                    ft.Text(
                                        "Доступ открыт только для учётной записи создателя системы.",
                                        size=13, color="#53607A",
                                    ),
                                    email_tf,
                                    ft.ElevatedButton("Открыть панель Администратора", bgcolor=BLUE, color="white", on_click=enter_admin),
                                ],
                            ),
                        ),
                    ],
                ),
            )
        )

    def render():
        root.controls.clear()
        admin_email = state["admin_email"]

        # Strict creator admin gate
        if admin_email != db.CREATOR_ADMIN_EMAIL:
            render_auth_gate()
            page.update()
            return

        body = ft.Column(expand=True, scroll=ft.ScrollMode.AUTO, spacing=14)
        tickets = db.get_tickets_for_user(admin_email)
        staff = db.get_staff(admin_email)
        kpi = db.compute_kpi(tickets)
        sec = state["section"]

        if sec == 0:
            body.controls.append(ft.Text("Дашборд KPI КазНУ", size=22, weight=ft.FontWeight.BOLD, color=NAVY))
            body.controls.append(
                ft.Row(wrap=True, spacing=12, run_spacing=12, controls=[
                    kpi_card("Поступившие проблемы", kpi["problems"], BLUE),
                    kpi_card("Kaizen-идеи", kpi["kaizens"], VIOLET),
                    kpi_card("% выполненных проблем", kpi["completed_pct"], EMERALD),
                    kpi_card("% внедренных Kaizen", kpi["implemented_pct"], VIOLET),
                    kpi_card("Ср. время реакции", kpi["avg_reaction"], NAVY),
                    kpi_card("Ср. время исполнения", kpi["avg_resolution"], BLUE),
                    kpi_card("% просроченных", kpi["overdue_pct"], CORAL),
                    kpi_card("Средняя оценка 1–5", kpi["avg_rating"], GOLD),
                    kpi_card("% повторных обращений", kpi["reopened_pct"], CORAL),
                ])
            )
            cats = {}
            for t in tickets:
                cats[t["category"]] = cats.get(t["category"], 0) + 1
            chart_rows = [
                ft.Row([
                    ft.Text(k, width=180, size=13),
                    ft.ProgressBar(value=v / max(len(tickets), 1), width=320, color=BLUE),
                    ft.Text(str(v), weight=ft.FontWeight.BOLD),
                ])
                for k, v in cats.items()
            ]
            body.controls.append(
                ft.Container(
                    bgcolor="white", border_radius=14, padding=16,
                    content=ft.Column([ft.Text("Распределение по категориям", weight=ft.FontWeight.BOLD, size=16)] + chart_rows),
                )
            )

        elif sec == 1:
            body.controls.append(ft.Text("Управление проблемами", size=22, weight=ft.FontWeight.BOLD, color=NAVY))
            staff_opts = [ft.dropdown.Option(s["full_name"]) for s in staff if s["active"] == 1]
            for t in [x for x in tickets if x["kind"] == "PROBLEM"]:
                prio_dd = ft.Dropdown(
                    label="Приоритет", value=t["priority"], width=140,
                    options=[ft.dropdown.Option(p) for p in ["Низкий", "Средний", "Высокий", "Критический"]],
                )
                exec_dd = ft.Dropdown(label="Исполнитель", value=t["assignee_name"] or (staff[0]["full_name"] if staff else ""), options=staff_opts, width=220)
                hrs_tf = ft.TextField(label="Срок (ч)", value=str(t["deadline_hours"]), width=90)
                body.controls.append(
                    ft.Container(
                        bgcolor="white", border_radius=14, padding=14,
                        content=ft.Column([
                            ft.Text(f"[{t['status']}] {t['title']}", weight=ft.FontWeight.BOLD, size=15, color=NAVY),
                            ft.Text(f"{t['location']} · Автор: {t['author_name']}", size=12, color="#53607A"),
                            ft.Text(t["description"], size=13),
                            ft.Row([
                                prio_dd, exec_dd, hrs_tf,
                                ft.ElevatedButton(
                                    "Назначить", bgcolor=BLUE, color="white",
                                    on_click=lambda e, tid=t["id"], p=prio_dd, ex=exec_dd, h=hrs_tf: (
                                        db.assign_ticket(admin_email, tid, p.value or "Средний", ex.value or "Даурен Сейтов", "Служба КазНУ", int(h.value or 24)),
                                        render(),
                                    ),
                                ),
                                ft.ElevatedButton(
                                    "Подтвердить отчёт", bgcolor=EMERALD, color="white",
                                    on_click=lambda e, tid=t["id"]: (db.confirm_completion(admin_email, tid, 5, "Проверено администратором"), render()),
                                ) if t["status"] == "ON_REVIEW" else ft.Container(),
                            ]),
                        ]),
                    )
                )

        elif sec == 2:
            body.controls.append(ft.Text("Экспертиза Kaizen-предложений", size=22, weight=ft.FontWeight.BOLD, color=NAVY))
            staff_opts = [ft.dropdown.Option(s["full_name"]) for s in staff if s["active"] == 1]
            for t in [x for x in tickets if x["kind"] == "KAIZEN"]:
                feas_tf = ft.TextField(label="Оценка целесообразности и ресурсов", value=t["feasibility_note"], width=320)
                rej_tf = ft.TextField(label="Причина отклонения (обязательно при отказе)", value=t["rejection_reason"], width=320)
                exec_dd = ft.Dropdown(label="Ответственный", value=staff[0]["full_name"] if staff else "", options=staff_opts, width=220)
                body.controls.append(
                    ft.Container(
                        bgcolor="white", border_radius=14, padding=14,
                        content=ft.Column([
                            ft.Text(f"[{t['status']}] {t['title']}", weight=ft.FontWeight.BOLD, size=15, color=VIOLET),
                            ft.Text(f"Реализация: {t['proposed_solution']} | Эффект: {t['expected_effect']}", size=13),
                            ft.Row([feas_tf, exec_dd]),
                            ft.Row([
                                ft.ElevatedButton(
                                    "Одобрить и назначить", bgcolor=EMERALD, color="white",
                                    on_click=lambda e, tid=t["id"], f=feas_tf, ex=exec_dd: (
                                        db.approve_kaizen(admin_email, tid, f.value or "Целесообразно", "Низкий", "Штатные ресурсы", ex.value or "Тимур Бекзатов", "Центр цифровизации"),
                                        render(),
                                    ),
                                ),
                                rej_tf,
                                ft.ElevatedButton(
                                    "Мотивированно отклонить", bgcolor=CORAL, color="white",
                                    on_click=lambda e, tid=t["id"], r=rej_tf, f=feas_tf: (
                                        db.reject_kaizen(admin_email, tid, r.value or "Требует доработки концепции", f.value or "Высокие затраты", "Высокий") if (r.value and len(r.value.strip()) >= 3) else None,
                                        render(),
                                    ),
                                ),
                            ]),
                        ]),
                    )
                )

        elif sec == 3:
            body.controls.append(ft.Text("Управление персоналом КазНУ", size=22, weight=ft.FontWeight.BOLD, color=NAVY))
            name_tf = ft.TextField(label="ФИО", width=220)
            dept_tf = ft.TextField(label="Отдел", width=220)
            spec_tf = ft.TextField(label="Специализация", width=220)
            phone_tf = ft.TextField(label="Телефон", width=160)
            body.controls.append(
                ft.Row([
                    name_tf, dept_tf, spec_tf, phone_tf,
                    ft.ElevatedButton(
                        "Добавить", bgcolor=BLUE, color="white",
                        on_click=lambda e: (db.add_staff(admin_email, name_tf.value, dept_tf.value, spec_tf.value, phone_tf.value), render()) if name_tf.value and dept_tf.value else None,
                    ),
                ])
            )
            for s in staff:
                body.controls.append(
                    ft.Container(
                        bgcolor="white", border_radius=12, padding=12,
                        content=ft.Text(f"{s['full_name']} — {s['department']} ({s['specialization']}) | {s['phone']}", weight=ft.FontWeight.W_600),
                    )
                )

        elif sec == 4:
            body.controls.append(ft.Text("Пользователи и назначение роли «Персонал»", size=22, weight=ft.FontWeight.BOLD, color=NAVY))
            inv_email_tf = ft.TextField(label="Email сотрудника", width=260)
            inv_name_tf = ft.TextField(label="ФИО", width=240)
            body.controls.append(
                ft.Row([
                    inv_email_tf, inv_name_tf,
                    ft.ElevatedButton(
                        "Выдать роль Персонала",
                        bgcolor=EMERALD,
                        color="white",
                        on_click=lambda e: (
                            db.set_user_role(admin_email, inv_email_tf.value, "STAFF", inv_name_tf.value or inv_email_tf.value),
                            render(),
                        ) if inv_email_tf.value and "@" in inv_email_tf.value else show_toast("Введите корректный email"),
                    ),
                ])
            )
            for u in db.get_all_users(admin_email):
                is_creator = u["email"] == db.CREATOR_ADMIN_EMAIL
                u_role = u["role"]
                action_btn = ft.Text("Создатель (неизменяемо)", color=GOLD, weight=ft.FontWeight.BOLD) if is_creator else (
                    ft.ElevatedButton(
                        "Назначить Персоналом",
                        bgcolor=EMERALD,
                        color="white",
                        on_click=lambda e, em=u["email"]: (db.set_user_role(admin_email, em, "STAFF"), render()),
                    ) if u_role != "STAFF" else ft.OutlinedButton(
                        "Снять в Пользователи",
                        on_click=lambda e, em=u["email"]: (db.set_user_role(admin_email, em, "USER"), render()),
                    )
                )
                body.controls.append(
                    ft.Container(
                        bgcolor="white", border_radius=12, padding=12,
                        content=ft.Row([
                            ft.Column([
                                ft.Text(f"{u['full_name']} ({u['email']})", weight=ft.FontWeight.BOLD),
                                ft.Text(f"Роль: {u_role}", size=12, color="#53607A"),
                            ], expand=True),
                            action_btn,
                        ]),
                    )
                )

        elif sec == 5:
            body.controls.append(ft.Text("Контроль сроков (SLA)", size=22, weight=ft.FontWeight.BOLD, color=NAVY))
            for t in sorted([x for x in tickets if x["status"] not in ("COMPLETED", "REJECTED")], key=lambda x: x["overdue"], reverse=True):
                body.controls.append(
                    ft.Container(
                        bgcolor="#FEE2E2" if t["overdue"] == 1 else "white", border_radius=12, padding=12,
                        content=ft.Text(f"{'ПРОСРОЧЕНО: ' if t['overdue'] == 1 else ''}{t['title']} | Дедлайн: {t['deadline_hours']}ч | Задержка: {t['delay_reason'] or '—'}"),
                    )
                )

        elif sec == 6:
            body.controls.append(ft.Text("Обратная связь и оценки", size=22, weight=ft.FontWeight.BOLD, color=NAVY))
            for t in [x for x in tickets if x["rating"] > 0]:
                body.controls.append(
                    ft.Container(
                        bgcolor="white", border_radius=12, padding=12,
                        content=ft.Text(f"{t['rating']}★ — {t['title']}: «{t['rating_feedback']}» ({t['author_name']})"),
                    )
                )

        else:
            body.controls.append(ft.Text("История операций", size=22, weight=ft.FontWeight.BOLD, color=NAVY))
            for h in db.get_history(admin_email):
                body.controls.append(
                    ft.Container(
                        bgcolor="white", border_radius=10, padding=10,
                        content=ft.Text(f"[{h['created_at'][:16]}] {h['action']} — {h['ticket_title']} ({h['actor_name']})"),
                    )
                )

        rail = ft.NavigationRail(
            selected_index=sec,
            bgcolor=NAVY_DEEP,
            label_type=ft.NavigationRailLabelType.ALL,
            min_width=180,
            destinations=[
                ft.NavigationRailDestination(icon=ft.Icons.DASHBOARD, label="Дашборд KPI"),
                ft.NavigationRailDestination(icon=ft.Icons.BUILD, label="Проблемы"),
                ft.NavigationRailDestination(icon=ft.Icons.AUTO_AWESOME, label="Kaizen-идеи"),
                ft.NavigationRailDestination(icon=ft.Icons.GROUPS, label="Персонал"),
                ft.NavigationRailDestination(icon=ft.Icons.MANAGE_ACCOUNTS, label="Пользователи"),
                ft.NavigationRailDestination(icon=ft.Icons.SCHEDULE, label="Контроль сроков"),
                ft.NavigationRailDestination(icon=ft.Icons.REVIEWS, label="Обратная связь"),
                ft.NavigationRailDestination(icon=ft.Icons.HISTORY, label="История"),
            ],
            on_change=lambda e: (state.update({"section": e.control.selected_index}), render()),
        )

        top_bar = ft.Container(
            bgcolor=NAVY,
            padding=ft.padding.symmetric(horizontal=20, vertical=12),
            content=ft.Row([
                ft.Image(src=crest_path, width=42, height=42, fit=ft.ImageFit.CONTAIN),
                ft.Column([
                    ft.Text("PatchNote — Администратор КазНУ", color="white", size=19, weight=ft.FontWeight.BOLD),
                    ft.Text("PatchNote — быстрые решения и Kaizen-идеи в КазНУ", color=GOLD, size=12),
                ], spacing=1),
                ft.Container(expand=True),
                ft.ElevatedButton("Обновить", icon=ft.Icons.REFRESH, bgcolor=BLUE, color="white", on_click=lambda _: render()),
                ft.OutlinedButton("Выйти", on_click=lambda _: (state.update({"admin_email": None}), render())),
            ]),
        )

        root.controls.extend([
            top_bar,
            ft.Row(
                expand=True,
                controls=[
                    rail,
                    ft.Container(content=body, expand=True, padding=20),
                ],
            ),
        ])
        page.update()

    page.add(root)
    render()

    def auto_sync():
        last_state = None
        while True:
            time.sleep(2.5)
            try:
                if state["admin_email"] == db.CREATOR_ADMIN_EMAIL:
                    cur = [(t["id"], t["status"], t["updated_at"]) for t in db.get_tickets_for_user(state["admin_email"])]
                    if last_state is not None and cur != last_state:
                        render()
                    last_state = cur
            except Exception:
                pass

    threading.Thread(target=auto_sync, daemon=True).start()


if __name__ == "__main__":
    ft.app(target=main)
