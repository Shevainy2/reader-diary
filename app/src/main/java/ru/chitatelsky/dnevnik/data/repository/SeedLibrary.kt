package ru.chitatelsky.dnevnik.data.repository

import ru.chitatelsky.dnevnik.data.cover.CoverStorage
import ru.chitatelsky.dnevnik.data.db.AppDatabase
import ru.chitatelsky.dnevnik.data.db.ReadingProgressEntity
import ru.chitatelsky.dnevnik.data.model.BookDraft
import ru.chitatelsky.dnevnik.data.model.BookFormat
import ru.chitatelsky.dnevnik.data.model.ReadingStatus
import ru.chitatelsky.dnevnik.data.model.SourceType
import java.time.LocalDate

private data class SeedNote(val text: String, val page: Int?, val chapter: String?)
private data class SeedBook(
    val cover: String,
    val title: String,
    val authors: List<String>,
    val series: String? = null,
    val seriesNumber: Float? = null,
    val genres: List<String>,
    val annotation: String,
    val year: Int,
    val publisher: String,
    val isbn: String? = null,
    val format: BookFormat = BookFormat.PAPER,
    val status: ReadingStatus,
    val current: Int? = null,
    val total: Int? = null,
    val rating: Int? = null,
    val chars: Long? = null,
    val addedDays: Int = 30,
    val startedDays: Int? = null,
    val finishedDays: Int? = null,
    val tags: String? = null,
    val language: String? = "ru",
    val originalLanguage: String? = null,
    val translators: String? = null,
    val source: SourceType = SourceType.MANUAL,
    val sourceTitle: String? = null,
    val notes: List<SeedNote> = emptyList(),
    val quotes: List<String> = emptyList(),
    val review: String? = null,
)

/**
 * A curated starter shelf for the first launch. Every row is a normal Room record:
 * it can be edited, deleted, exported and restored like any book entered by the user.
 */
object SeedLibrary {
    suspend fun seed(db: AppDatabase, coverStorage: CoverStorage, repository: BookRepository): Boolean {
        if (db.bookDao().count() > 0) return true
        val copied = coverStorage.copySeedCovers().toSet()
        val now = System.currentTimeMillis()
        val day = 24L * 60 * 60 * 1000
        fun ago(days: Int): Long = now - days.toLong() * day

        var readPages = 0
        for (seed in seeds()) {
            if (seed.cover !in copied) continue
            val draft = BookDraft(
                title = seed.title,
                annotation = seed.annotation,
                authors = seed.authors,
                seriesName = seed.series,
                seriesNumber = seed.seriesNumber,
                genres = seed.genres,
                keywords = seed.tags,
                publicationYear = seed.year,
                publisher = seed.publisher,
                isbn = seed.isbn,
                language = seed.language,
                originalLanguage = seed.originalLanguage,
                translators = seed.translators,
                format = seed.format,
                status = seed.status,
                currentPage = seed.current,
                totalPages = seed.total,
                rating = seed.rating,
                textCharacters = seed.chars,
                coverFile = seed.cover,
                startedAt = seed.startedDays?.let(::ago),
                finishedAt = seed.finishedDays?.let(::ago),
                sourceType = seed.source,
                sourceTitle = seed.sourceTitle,
                addedAt = ago(seed.addedDays),
            )
            val id = repository.saveDraft(draft, manualEdit = false)
            seed.notes.forEach { repository.saveNote(id, 0, it.text, it.page, it.chapter) }
            seed.quotes.forEach { repository.saveQuote(id, 0, it, null, null) }
            if (!seed.review.isNullOrBlank()) repository.saveReview(id, seed.review, seed.rating)
            if (seed.status == ReadingStatus.READ && seed.total != null) readPages += seed.total

            val sessions = db.readingDao().sessionsForBook(id)
            val session = sessions.firstOrNull()
            if (session != null && seed.status == ReadingStatus.READ && seed.total != null) {
                val start = seed.startedDays?.let(::ago) ?: session.startedAt
                val finish = seed.finishedDays?.let(::ago) ?: session.finishedAt ?: now
                runCatching {
                    db.readingDao().insertProgress(ReadingProgressEntity(bookId = id, sessionId = session.id, page = 0, totalPages = seed.total, recordedAt = start))
                    db.readingDao().insertProgress(ReadingProgressEntity(bookId = id, sessionId = session.id, page = seed.total, totalPages = seed.total, recordedAt = finish))
                }
            }
            if (seed.status == ReadingStatus.READING && seed.total != null && session != null) {
                val start = session.startedAt
                val current = seed.current ?: 0
                val snapshots = listOf(0, current / 3, current * 2 / 3, current)
                snapshots.forEachIndexed { index, page ->
                    db.readingDao().insertProgress(
                        ReadingProgressEntity(
                            bookId = id,
                            sessionId = session.id,
                            page = page,
                            totalPages = seed.total,
                            recordedAt = start + index * 2 * day,
                        )
                    )
                }
            }
        }

        val year = LocalDate.now().year
        val targetPages = ((readPages + 499) / 100 * 100 + 300).coerceAtLeast(1000)
        repository.saveGoal(
            year = year,
            targetBooks = 16,
            targetPages = targetPages,
            personalGoal = "Читать вдумчиво: одна книга в месяц, с заметками и цитатами.",
        )
        db.seriesDao().getByNormalizedName("северный цикл")?.let { series ->
            repository.updateSeriesMeta(series.id, totalVolumes = 2, isCompleted = true)
        }
        return true
    }

    private fun seeds(): List<SeedBook> = listOf(
        SeedBook(
            cover = "seed_01.png",
            title = "Хроники Тихого леса. Книга вторая",
            authors = listOf("Алексей Верещагин"),
            series = "Хроники Тихого леса", seriesNumber = 2f,
            genres = listOf("Фэнтези", "Приключения"),
            annotation = "Тихий лес просыпается после долгой зимы — и снова зовёт тех, кто умеет слышать. Лисе Грому предстоит пройти старую тропу до самого сердца чащи, где хранится карта исчезнувших поселений. Но чем ближе ответ, тем яснее становится: лес помнит каждое имя, которое в нём произнесли.",
            year = 2025, publisher = "Лесная типография", isbn = "978-5-00000-101-2",
            format = BookFormat.FB2, status = ReadingStatus.READING, current = 142, total = 343,
            chars = 438_000L, addedDays = 14, startedDays = 9,
            tags = "лес, древний орден, странствие, тайна, взросление",
            source = SourceType.FB2, sourceTitle = "Хроники_Тихого_леса_2.fb2",
            notes = listOf(
                SeedNote("Лес не пугает тишиной — он ждёт, когда ты сам назовёшь своё имя.", 24, "Глава 3. Шёпот корней"),
                SeedNote("Карта нарисована не для того, чтобы найти место, а чтобы вспомнить дорогу обратно. Сравнить с главой 9.", 68, "Глава 7. Дом на сваях"),
                SeedNote("Важная мысль: Гром не выбирает между долгом и свободой — он учится отвечать за оба.", 121, "Глава 12. Обратная тропа"),
            ),
            quotes = listOf(
                "Тихий лес не был пустым. Он просто умел молчать громче любого крика.",
                "Дорога появляется у того, кто готов идти, не зная, где она закончится.",
                "Каждое дерево помнит тень, которая когда-то под ним отдыхала.",
                "Не ищи знак. Стань тем, кто способен его прочесть.",
                "Иногда дом — это не место, а обещание вернуться.",
            ),
        ),
        SeedBook(
            cover = "seed_02.png", title = "Наследница ветра", authors = listOf("Елена Морозова"),
            series = "Хроники северных земель", seriesNumber = 1f,
            genres = listOf("Фэнтези", "Романтическое фэнтези"),
            annotation = "Юная картограф Айна слышит в северном ветре голоса забытых дорог. Когда наследный князь исчезает в день первого снега, она единственная соглашается отправиться на поиски — и обнаруживает, что за ветром стоит древнее королевство, о котором не писали в хрониках.",
            year = 2026, publisher = "Северный ветер", isbn = "978-5-00000-102-9",
            status = ReadingStatus.WANT, total = 416, chars = 510_000L, addedDays = 2,
            tags = "север, картография, магия ветра, путешествие",
        ),
        SeedBook(
            cover = "seed_03.png", title = "Тени старого города", authors = listOf("Артём Белов"),
            series = "Тени старого города", seriesNumber = 1f,
            genres = listOf("Детектив", "Исторический детектив"),
            annotation = "Осень 1913 года. В старом квартале один за другим исчезают часовщики, а на стенах появляются рисунки мелом. Следователь Илья Дорохов идёт по следу, который ведёт в подземелья под городской ратушей — и к тайне, которую кто-то очень старательно пытался забыть.",
            year = 2024, publisher = "Мосты", isbn = "978-5-00000-103-6",
            status = ReadingStatus.READ, current = 352, total = 352, rating = 5, chars = 452_000L,
            addedDays = 4, startedDays = 26, finishedDays = 8,
            tags = "детектив, старый город, часовщики, расследование",
            quotes = listOf("Город хранит свои тайны не в архивах, а в трещинах на стенах."),
            review = "Атмосферный исторический детектив с неторопливой интригой и очень живым городом. Развязка неожиданная, но честная.",
        ),
        SeedBook(
            cover = "seed_04.png", title = "Звёздный фарватер", authors = listOf("Никита Орлов"),
            series = "Звёздный фарватер", seriesNumber = 1f,
            genres = listOf("Научная фантастика", "Космическая фантастика"),
            annotation = "Межзвёздный лоцман Кай Радов получает заказ провести караван через Мёртвый фарватер — коридор, из которого ещё никто не возвращался дважды. На борту оказывается пассажирка без имени и груз, который нельзя открывать. До выхода из прыжка остаётся семь суток.",
            year = 2026, publisher = "Орбита", isbn = "978-5-00000-104-3",
            status = ReadingStatus.WANT, total = 384, chars = 470_000L, addedDays = 3,
            tags = "космос, лоцман, караван, тайна, гиперпрыжок",
        ),
        SeedBook(
            cover = "seed_05.png", title = "Письма к морю", authors = listOf("Анна Лебедева"),
            genres = listOf("Современная проза", "Романтическая проза"),
            annotation = "После переезда в маленький портовый город Вера начинает писать письма морю — о доме, о потерях и о том, как заново учиться радоваться простым вещам. Однажды на её письмо приходит ответ, написанный рукой, которой, казалось бы, неоткуда взяться.",
            year = 2023, publisher = "Тихий берег", isbn = "978-5-00000-105-0",
            status = ReadingStatus.READ, current = 304, total = 304, rating = 5, chars = 308_000L,
            addedDays = 375, startedDays = 368, finishedDays = 345,
            tags = "море, письма, исцеление, тихий город",
            review = "Тёплая и очень точная книга о том, что дом можно найти внутри себя. Перечитывать захочется каждое лето.",
        ),
        SeedBook(
            cover = "seed_06.png", title = "Сад поздних астр", authors = listOf("Мария Соколова"),
            genres = listOf("Современная проза"),
            annotation = "Три поколения женщин одной семьи встречаются в старом саду, чтобы продать дом. Но каждый вечер в саду распускаются астры, посаженные много лет назад, и разговоры, которые так долго откладывались, начинаются сами собой.",
            year = 2021, publisher = "Лунный свет", isbn = "978-5-00000-106-7",
            status = ReadingStatus.READ, current = 288, total = 288, rating = 4, chars = 290_000L,
            addedDays = 340, startedDays = 333, finishedDays = 315,
            tags = "семья, сад, память, осень",
        ),
        SeedBook(
            cover = "seed_07.png", title = "Последний смотритель", authors = listOf("Игорь Соколов"),
            series = "Смотрители маяков", seriesNumber = 3f,
            genres = listOf("Фэнтези", "Мистика"),
            annotation = "На далёком северном мысу маяк не гаснет уже двести лет. Когда его смотритель исчезает, в крепости находится запертая комната с картой огней — и становится ясно, что маяк освещает не только путь кораблям.",
            year = 2022, publisher = "Маяк", isbn = "978-5-00000-107-4",
            status = ReadingStatus.READ, current = 376, total = 376, rating = 5, chars = 420_000L,
            addedDays = 300, startedDays = 292, finishedDays = 286,
            tags = "маяк, море, смотрители, тайна, огонь",
            quotes = listOf("Свет не спорит с темнотой. Он просто продолжает светить."),
            review = "Лучшая часть цикла: тихая мистика, сильные образы и финал, после которого хочется перечитать первую главу.",
        ),
        SeedBook(
            cover = "seed_08.png", title = "Тихие воды", authors = listOf("Ольга Ветрова"),
            genres = listOf("Классическая проза"),
            annotation = "Повесть о лете на лесном озере, о рыбаке, который знает каждую отмель, и о мальчике, впервые понимающем, что взросление — это умение ждать. Книга для медленного чтения, где почти ничего не происходит и происходит всё самое важное.",
            year = 2019, publisher = "Речная", isbn = "978-5-00000-108-1",
            status = ReadingStatus.READ, current = 256, total = 256, rating = 4, chars = 246_000L,
            addedDays = 280, startedDays = 273, finishedDays = 252,
            tags = "озеро, лето, детство, природа, созерцание",
        ),
        SeedBook(
            cover = "seed_09.png", title = "Дом на краю осени", authors = listOf("Мария Соколова"),
            genres = listOf("Современная проза", "Мистика"),
            annotation = "Художница Ася возвращается в дом бабушки, где каждая комната помнит свой запах и свой звук. Она хочет написать серию картин об осени, но дом начинает отвечать ей собственными историями — о том, что было здесь до неё.",
            year = 2024, publisher = "Осенний свет", isbn = "978-5-00000-109-8",
            status = ReadingStatus.READ, current = 320, total = 320, rating = 5, chars = 338_000L,
            addedDays = 250, startedDays = 242, finishedDays = 218,
            tags = "дом, осень, живопись, память, семья",
            review = "Очень визуальная проза. Дом у Соколовой становится полноценным героем, а финал согревает, несмотря на осеннюю грусть.",
        ),
        SeedBook(
            cover = "seed_10.png", title = "Летопись севера", authors = listOf("Михаил Ковалёв"),
            series = "Северный цикл", seriesNumber = 1f,
            genres = listOf("Историческая проза", "Приключения"),
            annotation = "Скандинавский поход, полный опасностей и открытий, показан глазами молодого переписчика, которому поручено сохранить правду о князе, нежелавшем быть легендой. Море, руны и суровая красота фьордов.",
            year = 2020, publisher = "Арктика", isbn = "978-5-00000-110-4",
            status = ReadingStatus.READ, current = 416, total = 416, rating = 4, chars = 450_000L,
            addedDays = 230, startedDays = 222, finishedDays = 189,
            tags = "север, фьорды, летопись, руны, поход",
        ),
        SeedBook(
            cover = "seed_11.png", title = "Песнь о рассвете", authors = listOf("София Ренье"),
            translators = "Ирина Павлова", originalLanguage = "fr",
            genres = listOf("Поэзия", "Классическая проза"),
            annotation = "Небольшая книга стихотворений в прозе о свете, который возвращается после самой долгой ночи. Французская поэтесса говорит с читателем тихо и точно; перевод бережно сохраняет музыкальную ткань оригинала.",
            year = 2018, publisher = "Заря", isbn = "978-5-00000-111-1",
            status = ReadingStatus.READ, current = 272, total = 272, rating = 5, chars = 214_000L,
            addedDays = 175, startedDays = 168, finishedDays = 151,
            tags = "поэзия, рассвет, перевод, свет, тишина",
            review = "Книга, к которой хочется возвращаться по одному стихотворению. Перевод очень бережный.",
        ),
        SeedBook(
            cover = "seed_12.png", title = "Кости древних богов", authors = listOf("Роман Громов"),
            series = "Кости древних богов", seriesNumber = 2f,
            genres = listOf("Фэнтези", "Боевое фэнтези"),
            annotation = "Экспедиция археологов находит под пустыней храм, построенный из костей существ, которых не должно существовать. Пока учёные спорят о датировке, древняя кровь в жилах проводника начинает пробуждаться.",
            year = 2023, publisher = "Миф", isbn = "978-5-00000-112-8",
            status = ReadingStatus.READ, current = 384, total = 384, rating = 4, chars = 430_000L,
            addedDays = 165, startedDays = 157, finishedDays = 122,
            tags = "древние боги, археология, пустыня, магия крови",
        ),
        SeedBook(
            cover = "seed_13.png", title = "Седьмое небо", authors = listOf("Виктория Сталь"),
            genres = listOf("Фантастика", "Антиутопия"),
            annotation = "В городе, живущем на семи уровнях облаков, нижние этажи медленно уходят под воду. Инженер Лея получает шанс подняться на седьмой уровень — но для этого ей придётся доказать, что верхний мир не так идеален, как обещают его рекламные экраны.",
            year = 2025, publisher = "Контур", isbn = "978-5-00000-113-5",
            status = ReadingStatus.READ, current = 352, total = 352, rating = 4, chars = 390_000L,
            addedDays = 130, startedDays = 122, finishedDays = 88,
            tags = "антиутопия, облачный город, инженерия, неравенство",
        ),
        SeedBook(
            cover = "seed_14.png", title = "Тень на воде", authors = listOf("Павел Зимин"),
            series = "Смотрители маяков", seriesNumber = 1f,
            genres = listOf("Детектив"),
            annotation = "Ночной сторож порта находит в канале лодку без гребца. Единственный след — мокрая тень на стене старого моста. Дело поручают следователю, который сам когда-то служил на этом маяке.",
            year = 2022, publisher = "Маяк", isbn = "978-5-00000-114-2",
            status = ReadingStatus.READ, current = 224, total = 224, rating = 3, chars = 224_000L,
            addedDays = 90, startedDays = 83, finishedDays = 58,
            tags = "порт, канал, загадка, маяк, ночь",
        ),
        SeedBook(
            cover = "seed_15.png", title = "Зимняя гавань", authors = listOf("Елизавета Родина"),
            series = "Северный цикл", seriesNumber = 2f,
            genres = listOf("Современная проза", "Романтический роман"),
            annotation = "Снег засыпает маленький порт, а вместе с ним — старую судоверфь, которую собираются закрыть. Две женщины, встретившиеся здесь спустя десять лет, пытаются спасти дело своих отцов и заново собрать собственные жизни.",
            year = 2024, publisher = "Порт", isbn = "978-5-00000-115-9",
            status = ReadingStatus.READ, current = 336, total = 336, rating = 4, chars = 360_000L,
            addedDays = 60, startedDays = 52, finishedDays = 26,
            tags = "зима, порт, верфь, любовь, возвращение",
            review = "Уютная книга с настоящими взрослыми героями. Зимний порт прописан так, что слышно, как скрипит снег.",
        ),
        SeedBook(
            cover = "seed_16.png", title = "Неоконченная рукопись", authors = listOf("Глеб Северов"),
            genres = listOf("Мистика", "Триллер"),
            annotation = "Редактор получает пачку желтых листов без имени автора. История в них обрывается на середине фразы — и с каждым днём жизнь редактора начинает всё точнее повторять прочитанное.",
            year = 2020, publisher = "Архив", isbn = "978-5-00000-116-6",
            status = ReadingStatus.UNFINISHED, current = 90, total = 288, chars = 268_000L,
            addedDays = 74, startedDays = 68,
            tags = "рукопись, редактор, мистика, зеркало",
        ),
        SeedBook(
            cover = "seed_17.png", title = "Седьмая станция", authors = listOf("Кирилл Матвеев"),
            series = "Седьмая станция", seriesNumber = 1f,
            genres = listOf("Фантастика", "Триллер"),
            annotation = "В метро появляется станция, которой нет ни на одной схеме. Поезд делает на ней остановку ровно в 03:07. Диспетчер Илья Горев решает проверить журнал движения — и находит там собственное имя.",
            year = 2025, publisher = "Сигнал", isbn = "978-5-00000-117-3",
            status = ReadingStatus.WANT, total = 320, chars = 330_000L, addedDays = 5,
            tags = "метро, загадка, станция, время, триллер",
        ),
        SeedBook(
            cover = "seed_18.png", title = "Книга забытых имён", authors = listOf("Нина Аверина"),
            genres = listOf("Фэнтези", "Мистика"),
            annotation = "В библиотеке, куда попадают только потерянные вещи, хранится книга, в которой записано каждое имя, которое когда-либо забыли. Когда с её страниц начинает исчезать первая буква, хранительница понимает: кто-то стирает людей из памяти.",
            year = 2024, publisher = "Архив", isbn = "978-5-00000-118-0",
            status = ReadingStatus.WANT, total = 448, chars = 480_000L, addedDays = 8,
            tags = "библиотека, имена, память, магия, потерянные вещи",
        ),
        SeedBook(
            cover = "seed_19.png", title = "Там, где поют киты", authors = listOf("Лев Березин"),
            genres = listOf("Приключения", "Современная проза"),
            annotation = "Океанолог Марина идёт в северную экспедицию, чтобы записать песню редкого вида китов. Шторм уносит их судно к архипелагу, которого нет на картах, и теперь научный интерес уступает место простому вопросу: как вернуться домой.",
            year = 2023, publisher = "Тихий берег", isbn = "978-5-00000-119-7",
            status = ReadingStatus.WANT, total = 336, chars = 354_000L, addedDays = 9,
            tags = "океан, киты, экспедиция, архипелаг, шторм",
        ),
        SeedBook(
            cover = "seed_20.png", title = "Туман над гаванью", authors = listOf("Егор Лесков"),
            genres = listOf("Детектив", "Мистика"),
            annotation = "В туманном порту пропадают суда, выходящие строго по расписанию. Смотритель маяка утверждает, что каждую ночь видит в тумане огни лодки, которой не существует. След ведёт к старой лоцманской башне и к сделке, заключённой много лет назад.",
            year = 2021, publisher = "Порт", isbn = "978-5-00000-120-3",
            status = ReadingStatus.POSTPONED, current = 84, total = 336, chars = 352_000L,
            addedDays = 46, startedDays = 40,
            tags = "туман, гавань, маяк, лодка, тайна",
        ),
    )
}
