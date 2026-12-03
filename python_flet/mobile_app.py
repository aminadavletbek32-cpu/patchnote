import os
import threading
import time
import flet as ft
import shared_db as db

NAVY = "#1E2D52"
BLUE = "#2274B8"
GOLD = "#D99B4E"
BG = "#F4F7FB"
EMERALD = "#10B981"
CORAL = "#EF4444"
VIOLET = "#7C3AED"

STATUS_RU = {
    "NEW": ("Новая", BLUE),
    "ASSIGNED": ("Назначена", VIOLET),
    "IN_PROGRESS": ("В работе", "#D97706"),
    "ON_REVIEW": ("На проверке", GOLD),
    "REWORK": ("На доработке", CORAL),
    "COMPLETED": ("Выполнено", EMERALD),
    "REJECTED": ("Отклонено", "#6B7280"),
}

ROLE_RU = {
    "USER": "Пользователь",
    "STAFF": "Персонал",
    "ADMIN": "Администратор",
}


def main(page: ft.Page):
    db.init_db()
    page.title = "PatchNote — КазНУ (Мобильное приложение)"
    page.window.width = 390
    page.window.height = 844
    page.bgcolor = BG
    page.theme_mode = ft.ThemeMode.LIGHT
    page.padding = 0

    crest_path = os.path.join(os.path.dirname(os.path.abspath(__file__)), "казну.png")
    state = {"user": None, "tab": 0, "picked_photo": ""}
    root_container = ft.Column(expand=True, spacing=0)

    def show_toast(msg: str):
        page.snack_bar = ft.SnackBar(ft.Text(msg))
        page.snack_bar.open = True
        page.update()

    def on_photo_picked(e: ft.FilePickerResultEvent):
        if e.files:
            state["picked_photo"] = e.files[0].path
            show_toast(f"Фото выбрано: {e.files[0].name}")

    file_picker = ft.FilePicker(on_result=on_photo_picked)
    page.overlay.append(file_picker)

    def sign_out(_=None):
        state["user"] = None
        state["tab"] = 0
        state["picked_photo"] = ""
        render()

    def build_user_content(content_col: ft.Column, email: str, full_name: str, role: str):
        # Logic-level route guard
        if role not in ("USER", "ADMIN"):
            content_col.controls.append(ft.Text("Доступ запрещён", color=CORAL, weight=ft.FontWeight.BOLD))
            return

        tab = state["tab"]
        if tab == 0:
            tickets = db.get_tickets_for_user(email)
            content_col.controls.append(
                ft.Text("Мои заявки и Kaizen-идеи", size=18, weight=ft.FontWeight.BOLD, color=NAVY)
            )
            if not tickets:
                content_col.controls.append(
                    ft.Container(
                        bgcolor="white", border_radius=14, padding=16,
                        content=ft.Text("У вас пока нет заявок. Перейдите во вкладку «Подать».", color="#53607A"),
                    )
                )
            for t in tickets:
                st_label, st_color = STATUS_RU.get(t["status"], (t["status"], BLUE))
                actions = []
                if t["status"] == "ON_REVIEW":
                    actions.append(
                        ft.ElevatedButton(
                            "Подтвердить (5★)",
                            bgcolor=EMERALD,
                            color="white",
                            on_click=lambda e, tid=t["id"]: _safe_action(
                                lambda: db.confirm_completion(email, tid, 5, "Подтверждено в мобильном приложении")
                            ),
                        )
                    )
                    actions.append(
                        ft.OutlinedButton(
                            "На доработку",
                            on_click=lambda e, tid=t["id"]: _safe_action(
                                lambda: db.return_rework(email, tid, "Требуется доработка (проверка пользователя)")
                            ),
                        )
                    )
                content_col.controls.append(
                    ft.Container(
                        bgcolor="white",
                        border_radius=14,
                        padding=12,
                        content=ft.Column(
                            spacing=6,
                            controls=[
                                ft.Row([
                                    ft.Container(
                                        bgcolor=VIOLET if t["kind"] == "KAIZEN" else NAVY,
                                        border_radius=6,
                                        padding=ft.padding.symmetric(horizontal=8, vertical=3),
                                        content=ft.Text("Kaizen" if t["kind"] == "KAIZEN" else "Проблема", color="white", size=11),
                                    ),
                                    ft.Container(
                                        bgcolor=st_color,
                                        border_radius=6,
                                        padding=ft.padding.symmetric(horizontal=8, vertical=3),
                                        content=ft.Text(st_label, color="white", size=11),
                                    ),
                                ]),
                                ft.Text(t["title"], weight=ft.FontWeight.BOLD, size=15, color=NAVY),
                                ft.Text(f"{t['location']} · {t['category']}", size=12, color="#53607A"),
                                ft.Text(t["description"], size=13),
                                ft.Row(actions) if actions else ft.Container(),
                            ],
                        ),
                    )
                )
        elif tab == 1:
            kind_dd = ft.Dropdown(
                label="Тип обращения",
                value="PROBLEM",
                options=[
                    ft.dropdown.Option("PROBLEM", "Проблема на кампусе"),
                    ft.dropdown.Option("KAIZEN", "Kaizen-предложение"),
                ],
            )
            title_tf = ft.TextField(label="Название *")
            cat_dd = ft.Dropdown(
                label="Категория",
                value="Аудитории и техника",
                options=[
                    ft.dropdown.Option("Аудитории и техника"),
                    ft.dropdown.Option("Wi-Fi и Сеть"),
                    ft.dropdown.Option("Общежитие"),
                    ft.dropdown.Option("Библиотека"),
                    ft.dropdown.Option("Цифровизация"),
                ],
            )
            loc_tf = ft.TextField(label="Корпус / аудитория *")
            desc_tf = ft.TextField(label="Описание *", multiline=True, min_lines=2)
            sol_tf = ft.TextField(label="Предлагаемое решение / способ реализации")
            eff_tf = ft.TextField(label="Ожидаемый эффект (для Kaizen)")

            def submit_form(_):
                if not title_tf.value or not loc_tf.value or not desc_tf.value:
                    show_toast("Заполните обязательные поля")
                    return
                db.create_ticket(
                    kind=kind_dd.value or "PROBLEM",
                    title=title_tf.value,
                    category=cat_dd.value or "Кампус-сервис",
                    location=loc_tf.value,
                    description=desc_tf.value,
                    proposed_solution=sol_tf.value or "",
                    expected_effect=eff_tf.value or "",
                    before_photo=state["picked_photo"],
                    author_name=full_name,
                    author_email=email,
                )
                state["picked_photo"] = ""
                state["tab"] = 0
                render()

            content_col.controls.extend([
                ft.Text("Подать заявку / Kaizen", size=18, weight=ft.FontWeight.BOLD, color=NAVY),
                kind_dd, title_tf, cat_dd, loc_tf, desc_tf, sol_tf, eff_tf,
                ft.OutlinedButton("Прикрепить фото", icon=ft.Icons.ADD_A_PHOTO, on_click=lambda _: file_picker.pick_files()),
                ft.ElevatedButton("Отправить в КазНУ", bgcolor=BLUE, color="white", on_click=submit_form),
            ])
        else:
            notifs = db.get_notifications_for_user(email)
            content_col.controls.append(ft.Text("Мои уведомления", size=18, weight=ft.FontWeight.BOLD, color=NAVY))
            if not notifs:
                content_col.controls.append(ft.Text("Новых уведомлений нет.", color="#53607A"))
            for n in notifs:
                content_col.controls.append(
                    ft.Container(
                        bgcolor="white", border_radius=12, padding=12,
                        content=ft.Column([ft.Text(n["title"], weight=ft.FontWeight.BOLD), ft.Text(n["message"], size=13)]),
                    )
                )

    def build_staff_content(content_col: ft.Column, email: str, full_name: str, role: str):
        # Logic-level route guard
        if role not in ("STAFF", "ADMIN"):
            content_col.controls.append(
                ft.Container(
                    bgcolor="white", border_radius=14, padding=16,
                    content=ft.Text("Доступ запрещён: требуются права Персонала.", color=CORAL, weight=ft.FontWeight.BOLD),
                )
            )
            return

        tab = state["tab"]
        tickets = db.get_tickets_for_user(email)
        if tab == 0:
            active = [t for t in tickets if t["status"] in ("ASSIGNED", "IN_PROGRESS", "REWORK")]
            content_col.controls.append(ft.Text("Назначенные задачи", size=18, weight=ft.FontWeight.BOLD, color=NAVY))
            if not active:
                content_col.controls.append(ft.Text("Активных задач нет.", color="#53607A"))
            for t in active:
                comment_tf = ft.TextField(label="Отчёт «После»", dense=True)
                delay_tf = ft.TextField(label="Причина задержки", dense=True)
                content_col.controls.append(
                    ft.Container(
                        bgcolor="white", border_radius=14, padding=12,
                        content=ft.Column(spacing=6, controls=[
                            ft.Text(t["title"], weight=ft.FontWeight.BOLD, color=NAVY),
                            ft.Text(f"{t['location']} · Исполнитель: {t['assignee_name'] or 'Свободно'}", size=12, color="#53607A"),
                            ft.Row([
                                ft.ElevatedButton(
                                    "Принять в работу", bgcolor=BLUE, color="white",
                                    on_click=lambda e, tid=t["id"]: _safe_action(
                                        lambda: db.accept_task(email, tid, full_name)
                                    ),
                                ),
                            ]),
                            delay_tf,
                            ft.OutlinedButton(
                                "Указать задержку",
                                on_click=lambda e, tid=t["id"], tf=delay_tf: _safe_action(
                                    lambda: db.report_delay(email, tid, tf.value or "Ожидание материалов")
                                ),
                            ),
                            comment_tf,
                            ft.ElevatedButton(
                                "Отправить отчёт «После»", bgcolor=EMERALD, color="white",
                                on_click=lambda e, tid=t["id"], tf=comment_tf: _safe_action(
                                    lambda: db.submit_completion(email, tid, tf.value or "Работы выполнены", state["picked_photo"])
                                ),
                            ),
                        ]),
                    )
                )
        elif tab == 1:
            archive = [t for t in tickets if t["status"] in ("ON_REVIEW", "COMPLETED")]
            content_col.controls.append(ft.Text("На проверке и выполненные", size=18, weight=ft.FontWeight.BOLD, color=NAVY))
            for t in archive:
                st_label, st_color = STATUS_RU.get(t["status"], (t["status"], BLUE))
                content_col.controls.append(
                    ft.Container(
                        bgcolor="white", border_radius=14, padding=12,
                        content=ft.Column([
                            ft.Text(f"[{st_label}] {t['title']}", weight=ft.FontWeight.BOLD, color=NAVY),
                            ft.Text(t["location"], size=12, color="#53607A"),
                        ]),
                    )
                )
        else:
            notifs = db.get_notifications_for_user(email)
            content_col.controls.append(ft.Text("Уведомления персонала", size=18, weight=ft.FontWeight.BOLD, color=NAVY))
            for n in notifs:
                content_col.controls.append(
                    ft.Container(bgcolor="white", border_radius=12, padding=12, content=ft.Column([ft.Text(n["title"], weight=ft.FontWeight.BOLD), ft.Text(n["message"])]))
                )

    def _safe_action(fn):
        try:
            fn()
            render()
        except PermissionError as err:
            show_toast(str(err))

    def render_login():
        email_tf = ft.TextField(label="Email *", hint_text="student@kaznu.kz")
        name_tf = ft.TextField(label="ФИО / Имя *", hint_text="Айгерим Нурланова")

        def do_login(_):
            if not email_tf.value or "@" not in email_tf.value or not name_tf.value:
                show_toast("Введите корректный Email и имя")
                return
            user = db.register_or_login_user(email_tf.value, name_tf.value)
            state["user"] = user
            state["tab"] = 0
            render()

        root_container.controls.append(
            ft.Container(
                expand=True,
                bgcolor=NAVY,
                padding=24,
                content=ft.Column(
                    alignment=ft.MainAxisAlignment.CENTER,
                    horizontal_alignment=ft.CrossAxisAlignment.CENTER,
                    spacing=14,
                    controls=[
                        ft.Image(src=crest_path, width=84, height=84, fit=ft.ImageFit.CONTAIN),
                        ft.Text("PatchNote КазНУ", size=24, weight=ft.FontWeight.BOLD, color="white"),
                        ft.Text("Быстрые решения и Kaizen-идеи", size=13, color=GOLD),
                        ft.Container(
                            bgcolor="white",
                            border_radius=16,
                            padding=16,
                            content=ft.Column(
                                spacing=10,
                                controls=[
                                    ft.Text("Вход / Регистрация", size=17, weight=ft.FontWeight.BOLD, color=NAVY),
                                    ft.Text(
                                        "Новым аккаунтам автоматически присваивается роль «Пользователь». Роль «Персонал» назначает только Администратор.",
                                        size=12, color="#53607A",
                                    ),
                                    email_tf,
                                    name_tf,
                                    ft.ElevatedButton("Войти", bgcolor=BLUE, color="white", width=320, on_click=do_login),
                                ],
                            ),
                        ),
                    ],
                ),
            )
        )

    def render():
        root_container.controls.clear()
        user = state["user"]
        if not user:
            render_login()
            page.update()
            return

        # Re-read role from DB on every render so revocations/promotions take effect immediately
        fresh_user = db.get_user(user["email"])
        if not fresh_user:
            sign_out()
            return
        state["user"] = fresh_user
        role = fresh_user["role"]
        email = fresh_user["email"]
        full_name = fresh_user["full_name"]

        role_bg = GOLD if role == "ADMIN" else (EMERALD if role == "STAFF" else BLUE)
        role_fg = NAVY if role == "ADMIN" else "white"

        header = ft.Container(
            bgcolor=NAVY,
            padding=12,
            content=ft.Column([
                ft.Row([
                    ft.Image(src=crest_path, width=38, height=38, fit=ft.ImageFit.CONTAIN),
                    ft.Column([
                        ft.Text("PatchNote", color="white", weight=ft.FontWeight.BOLD, size=18),
                        ft.Text("Быстрые решения и Kaizen-идеи в КазНУ", color=GOLD, size=11),
                    ], spacing=1, expand=True),
                    ft.IconButton(ft.Icons.REFRESH, icon_color="white", on_click=lambda _: render()),
                    ft.IconButton(ft.Icons.LOGOUT, icon_color="white", on_click=sign_out),
                ]),
                ft.Row([
                    ft.Container(
                        bgcolor=role_bg,
                        border_radius=12,
                        padding=ft.padding.symmetric(horizontal=10, vertical=4),
                        content=ft.Text(f"Роль: {ROLE_RU.get(role, 'Пользователь')}", color=role_fg, size=12, weight=ft.FontWeight.BOLD),
                    ),
                    ft.Text(full_name, color="white", size=12, expand=True),
                ]),
            ]),
        )

        content_col = ft.Column(expand=True, scroll=ft.ScrollMode.AUTO, spacing=10)

        if role == "STAFF":
            build_staff_content(content_col, email, full_name, role)
            nav_bar = ft.NavigationBar(
                selected_index=state["tab"],
                destinations=[
                    ft.NavigationBarDestination(icon=ft.Icons.ENGINEERING, label="Задачи"),
                    ft.NavigationBarDestination(icon=ft.Icons.INVENTORY_2, label="На проверке"),
                    ft.NavigationBarDestination(icon=ft.Icons.NOTIFICATIONS, label="Уведомления"),
                ],
                on_change=lambda e: (state.update({"tab": e.control.selected_index}), render()),
            )
        else:
            # USER (and ADMIN using mobile app) sees strictly User workspace — Admin panel is exclusively in admin_desktop.py
            build_user_content(content_col, email, full_name, role)
            nav_bar = ft.NavigationBar(
                selected_index=state["tab"],
                destinations=[
                    ft.NavigationBarDestination(icon=ft.Icons.LIST_ALT, label="Мои заявки"),
                    ft.NavigationBarDestination(icon=ft.Icons.ADD_CIRCLE, label="Подать"),
                    ft.NavigationBarDestination(icon=ft.Icons.NOTIFICATIONS, label="Уведомления"),
                ],
                on_change=lambda e: (state.update({"tab": e.control.selected_index}), render()),
            )

        root_container.controls.extend([
            header,
            ft.Container(content=content_col, expand=True, padding=12),
            nav_bar,
        ])
        page.update()

    page.add(root_container)
    render()

    def auto_sync():
        last_len = -1
        while True:
            time.sleep(2.5)
            try:
                if state["user"]:
                    cur = len(db.get_tickets_for_user(state["user"]["email"]))
                    if last_len != -1 and cur != last_len:
                        render()
                    last_len = cur
            except Exception:
                pass

    threading.Thread(target=auto_sync, daemon=True).start()


if __name__ == "__main__":
    ft.app(target=main)
