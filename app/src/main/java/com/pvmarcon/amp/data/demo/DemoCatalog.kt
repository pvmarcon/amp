package com.pvmarcon.amp.data.demo

import com.pvmarcon.amp.domain.model.Album
import com.pvmarcon.amp.domain.model.Artist
import com.pvmarcon.amp.domain.model.AudioQualityInfo
import com.pvmarcon.amp.domain.model.Genre
import com.pvmarcon.amp.domain.model.HomeFeed
import com.pvmarcon.amp.domain.model.Playlist
import com.pvmarcon.amp.domain.model.Song
import com.pvmarcon.amp.domain.model.SyncedLyrics
import com.pvmarcon.amp.domain.parser.LrcParser

object DemoCatalog {

    private val flacHiFi = AudioQualityInfo(
        format = "FLAC",
        bitRateKbps = 1411,
        sampleRateHz = 44_100,
        bitDepth = 16
    )

    private val flacStudio = AudioQualityInfo(
        format = "FLAC",
        bitRateKbps = 2116,
        sampleRateHz = 96_000,
        bitDepth = 24
    )

    private val opusHigh = AudioQualityInfo(
        format = "OPUS",
        bitRateKbps = 192,
        sampleRateHz = 48_000,
        bitDepth = null
    )

    val songs: List<Song> = listOf(
        // Album 1: Frequência Noturna (demo-cover-midnight)
        Song(
            id = "demo-song-1",
            title = "Neon na Avenida",
            artist = "Noite Elétrica",
            artistId = "demo-artist-1",
            album = "Frequência Noturna",
            albumId = "demo-album-1",
            trackNumber = 1,
            durationSeconds = 218,
            year = 2024,
            genre = "Synthwave",
            coverArtId = "demo-cover-midnight",
            isStarred = true,
            playCount = 42,
            quality = flacHiFi
        ),
        Song(
            id = "demo-song-2",
            title = "Sinal de Meia-Noite",
            artist = "Noite Elétrica",
            artistId = "demo-artist-1",
            album = "Frequência Noturna",
            albumId = "demo-album-1",
            trackNumber = 2,
            durationSeconds = 244,
            year = 2024,
            genre = "Synthwave",
            coverArtId = "demo-cover-midnight",
            isStarred = false,
            playCount = 29,
            quality = flacHiFi
        ),
        Song(
            id = "demo-song-3",
            title = "Chuva no Asfalto",
            artist = "Noite Elétrica",
            artistId = "demo-artist-1",
            album = "Frequência Noturna",
            albumId = "demo-album-1",
            trackNumber = 3,
            durationSeconds = 205,
            year = 2024,
            genre = "Synthwave",
            coverArtId = "demo-cover-midnight",
            isStarred = true,
            playCount = 37,
            quality = flacHiFi
        ),

        // Album 2: Âmbar & Vinil (demo-cover-amber)
        Song(
            id = "demo-song-4",
            title = "Café de Domingo",
            artist = "Solaris Acústico",
            artistId = "demo-artist-2",
            album = "Âmbar & Vinil",
            albumId = "demo-album-2",
            trackNumber = 1,
            durationSeconds = 196,
            year = 2023,
            genre = "MPB Indie",
            coverArtId = "demo-cover-amber",
            isStarred = true,
            playCount = 51,
            quality = flacStudio
        ),
        Song(
            id = "demo-song-5",
            title = "Luz de Fim de Tarde",
            artist = "Solaris Acústico",
            artistId = "demo-artist-2",
            album = "Âmbar & Vinil",
            albumId = "demo-album-2",
            trackNumber = 2,
            durationSeconds = 231,
            year = 2023,
            genre = "MPB Indie",
            coverArtId = "demo-cover-amber",
            isStarred = false,
            playCount = 24,
            quality = flacStudio
        ),
        Song(
            id = "demo-song-6",
            title = "Cartas Sem CEP",
            artist = "Solaris Acústico",
            artistId = "demo-artist-2",
            album = "Âmbar & Vinil",
            albumId = "demo-album-2",
            trackNumber = 3,
            durationSeconds = 212,
            year = 2023,
            genre = "MPB Indie",
            coverArtId = "demo-cover-amber",
            isStarred = false,
            playCount = 19,
            quality = flacStudio
        ),

        // Album 3: Jardim Esmeralda (demo-cover-emerald)
        Song(
            id = "demo-song-7",
            title = "Orvalho em Si Menor",
            artist = "Solaris Acústico",
            artistId = "demo-artist-2",
            album = "Jardim Esmeralda",
            albumId = "demo-album-3",
            trackNumber = 1,
            durationSeconds = 184,
            year = 2025,
            genre = "Lo-Fi Jazz",
            coverArtId = "demo-cover-emerald",
            isStarred = true,
            playCount = 33,
            quality = opusHigh
        ),
        Song(
            id = "demo-song-8",
            title = "Estufa de Vidro",
            artist = "Solaris Acústico",
            artistId = "demo-artist-2",
            album = "Jardim Esmeralda",
            albumId = "demo-album-3",
            trackNumber = 2,
            durationSeconds = 209,
            year = 2025,
            genre = "Lo-Fi Jazz",
            coverArtId = "demo-cover-emerald",
            isStarred = false,
            playCount = 21,
            quality = opusHigh
        ),
        Song(
            id = "demo-song-9",
            title = "Brisa na Varanda",
            artist = "Solaris Acústico",
            artistId = "demo-artist-2",
            album = "Jardim Esmeralda",
            albumId = "demo-album-3",
            trackNumber = 3,
            durationSeconds = 198,
            year = 2025,
            genre = "Lo-Fi Jazz",
            coverArtId = "demo-cover-emerald",
            isStarred = false,
            playCount = 16,
            quality = opusHigh
        ),

        // Album 4: Pulso Carmesim (demo-cover-crimson)
        Song(
            id = "demo-song-10",
            title = "Fogo Lento",
            artist = "Círculo Carmesim",
            artistId = "demo-artist-4",
            album = "Pulso Carmesim",
            albumId = "demo-album-4",
            trackNumber = 1,
            durationSeconds = 227,
            year = 2022,
            genre = "Rock Alternativo",
            coverArtId = "demo-cover-crimson",
            isStarred = true,
            playCount = 46,
            quality = flacHiFi
        ),
        Song(
            id = "demo-song-11",
            title = "Eco na Garagem",
            artist = "Círculo Carmesim",
            artistId = "demo-artist-4",
            album = "Pulso Carmesim",
            albumId = "demo-album-4",
            trackNumber = 2,
            durationSeconds = 252,
            year = 2022,
            genre = "Rock Alternativo",
            coverArtId = "demo-cover-crimson",
            isStarred = false,
            playCount = 31,
            quality = flacHiFi
        ),
        Song(
            id = "demo-song-12",
            title = "Último Amplificador",
            artist = "Círculo Carmesim",
            artistId = "demo-artist-4",
            album = "Pulso Carmesim",
            albumId = "demo-album-4",
            trackNumber = 3,
            durationSeconds = 264,
            year = 2022,
            genre = "Rock Alternativo",
            coverArtId = "demo-cover-crimson",
            isStarred = true,
            playCount = 39,
            quality = flacHiFi
        ),

        // Album 5: Horizonte Atlântico (demo-cover-ocean)
        Song(
            id = "demo-song-13",
            title = "Farol do Sul",
            artist = "Maré Alta",
            artistId = "demo-artist-3",
            album = "Horizonte Atlântico",
            albumId = "demo-album-5",
            trackNumber = 1,
            durationSeconds = 238,
            year = 2024,
            genre = "Eletrônica Ambient",
            coverArtId = "demo-cover-ocean",
            isStarred = true,
            playCount = 35,
            quality = flacHiFi
        ),
        Song(
            id = "demo-song-14",
            title = "Maré de Inverno",
            artist = "Maré Alta",
            artistId = "demo-artist-3",
            album = "Horizonte Atlântico",
            albumId = "demo-album-5",
            trackNumber = 2,
            durationSeconds = 249,
            year = 2024,
            genre = "Eletrônica Ambient",
            coverArtId = "demo-cover-ocean",
            isStarred = false,
            playCount = 22,
            quality = flacHiFi
        ),
        Song(
            id = "demo-song-15",
            title = "Espuma e Sal",
            artist = "Maré Alta",
            artistId = "demo-artist-3",
            album = "Horizonte Atlântico",
            albumId = "demo-album-5",
            trackNumber = 3,
            durationSeconds = 215,
            year = 2024,
            genre = "Eletrônica Ambient",
            coverArtId = "demo-cover-ocean",
            isStarred = false,
            playCount = 18,
            quality = flacHiFi
        ),

        // Album 6: Névoa Violeta (demo-cover-violet)
        Song(
            id = "demo-song-16",
            title = "Satélite em Órbita",
            artist = "Noite Elétrica",
            artistId = "demo-artist-1",
            album = "Névoa Violeta",
            albumId = "demo-album-6",
            trackNumber = 1,
            durationSeconds = 221,
            year = 2025,
            genre = "Dream Pop",
            coverArtId = "demo-cover-violet",
            isStarred = true,
            playCount = 44,
            quality = opusHigh
        ),
        Song(
            id = "demo-song-17",
            title = "Vidro Fosco",
            artist = "Noite Elétrica",
            artistId = "demo-artist-1",
            album = "Névoa Violeta",
            albumId = "demo-album-6",
            trackNumber = 2,
            durationSeconds = 203,
            year = 2025,
            genre = "Dream Pop",
            coverArtId = "demo-cover-violet",
            isStarred = false,
            playCount = 27,
            quality = opusHigh
        ),
        Song(
            id = "demo-song-18",
            title = "Antes do Amanhecer",
            artist = "Noite Elétrica",
            artistId = "demo-artist-1",
            album = "Névoa Violeta",
            albumId = "demo-album-6",
            trackNumber = 3,
            durationSeconds = 234,
            year = 2025,
            genre = "Dream Pop",
            coverArtId = "demo-cover-violet",
            isStarred = false,
            playCount = 25,
            quality = opusHigh
        )
    )

    val albums: List<Album> = listOf(
        buildAlbum(
            id = "demo-album-1",
            title = "Frequência Noturna",
            artist = "Noite Elétrica",
            artistId = "demo-artist-1",
            year = 2024,
            genre = "Synthwave",
            coverArtId = "demo-cover-midnight",
            isStarred = true
        ),
        buildAlbum(
            id = "demo-album-2",
            title = "Âmbar & Vinil",
            artist = "Solaris Acústico",
            artistId = "demo-artist-2",
            year = 2023,
            genre = "MPB Indie",
            coverArtId = "demo-cover-amber",
            isStarred = true
        ),
        buildAlbum(
            id = "demo-album-3",
            title = "Jardim Esmeralda",
            artist = "Solaris Acústico",
            artistId = "demo-artist-2",
            year = 2025,
            genre = "Lo-Fi Jazz",
            coverArtId = "demo-cover-emerald",
            isStarred = false
        ),
        buildAlbum(
            id = "demo-album-4",
            title = "Pulso Carmesim",
            artist = "Círculo Carmesim",
            artistId = "demo-artist-4",
            year = 2022,
            genre = "Rock Alternativo",
            coverArtId = "demo-cover-crimson",
            isStarred = true
        ),
        buildAlbum(
            id = "demo-album-5",
            title = "Horizonte Atlântico",
            artist = "Maré Alta",
            artistId = "demo-artist-3",
            year = 2024,
            genre = "Eletrônica Ambient",
            coverArtId = "demo-cover-ocean",
            isStarred = false
        ),
        buildAlbum(
            id = "demo-album-6",
            title = "Névoa Violeta",
            artist = "Noite Elétrica",
            artistId = "demo-artist-1",
            year = 2025,
            genre = "Dream Pop",
            coverArtId = "demo-cover-violet",
            isStarred = true
        )
    )

    val artists: List<Artist> = listOf(
        buildArtist(
            id = "demo-artist-1",
            name = "Noite Elétrica",
            coverArtId = "demo-cover-midnight",
            isStarred = true
        ),
        buildArtist(
            id = "demo-artist-2",
            name = "Solaris Acústico",
            coverArtId = "demo-cover-amber",
            isStarred = true
        ),
        buildArtist(
            id = "demo-artist-3",
            name = "Maré Alta",
            coverArtId = "demo-cover-ocean",
            isStarred = false
        ),
        buildArtist(
            id = "demo-artist-4",
            name = "Círculo Carmesim",
            coverArtId = "demo-cover-crimson",
            isStarred = true
        )
    )

    val playlists: List<Playlist> = listOf(
        buildPlaylist(
            id = "demo-playlist-1",
            name = "Favoritos em Alta",
            comment = "Smart Playlist · Faixas favoritadas com mais reproduções",
            coverArtId = "demo-cover-crimson",
            isSmart = true,
            songIds = songs.filter { it.isStarred }.sortedByDescending { it.playCount }.map { it.id }
        ),
        buildPlaylist(
            id = "demo-playlist-2",
            name = "Madrugada em Hi-Fi",
            comment = "Sessão noturna em áudio sem perdas",
            coverArtId = "demo-cover-midnight",
            isSmart = false,
            songIds = listOf(
                "demo-song-1",
                "demo-song-16",
                "demo-song-13",
                "demo-song-3",
                "demo-song-14",
                "demo-song-18"
            )
        ),
        buildPlaylist(
            id = "demo-playlist-3",
            name = "Foco & Estrada",
            comment = "Acústico, jazz e batidas suaves para concentrar",
            coverArtId = "demo-cover-emerald",
            isSmart = false,
            songIds = listOf(
                "demo-song-4",
                "demo-song-7",
                "demo-song-5",
                "demo-song-8",
                "demo-song-9",
                "demo-song-15"
            )
        )
    )

    val genres: List<Genre> = songs
        .mapNotNull { it.genre }
        .distinct()
        .map { genreName ->
            Genre(
                name = genreName,
                songCount = songs.count { it.genre == genreName },
                albumCount = albums.count { it.genre == genreName }
            )
        }
        .sortedByDescending { it.songCount }

    val homeFeed: HomeFeed = HomeFeed(
        recentlyPlayed = listOf(albums[0], albums[5], albums[1], albums[3]),
        recentlyAdded = listOf(albums[2], albums[5], albums[4], albums[0]),
        mostPlayed = listOf(albums[1], albums[3], albums[0], albums[4]),
        randomAlbums = listOf(albums[4], albums[2], albums[3], albums[1], albums[5], albums[0])
    )

    private val rawLyricsBySongId: Map<String, String> = mapOf(
        "demo-song-1" to """
            [00:02.00]Faróis cortando a bruma da avenida
            [00:08.50]O vidro reflete o neon em azul
            [00:15.00]Cada semáforo pulsa na batida
            [00:22.00]Enquanto a cidade silencia ao sul
            [00:29.50]Sobe o sintetizador no peito
            [00:36.00]Nenhuma pressa de chegar ao fim
            [00:43.00]Na frequência certa o tempo fica estreito
            [00:50.50]A madrugada inteira toca só pra mim
        """.trimIndent(),
        "demo-song-2" to """
            [00:02.00]No rádio antigo um chiado de estação
            [00:09.00]Sinal de meia-noite atravessando o ar
            [00:16.50]Guardei teu nome em cada compasso
            [00:23.00]Como um segredo pronto pra voltar
            [00:30.00]As antenas brilham sobre os prédios frios
            [00:37.50]Ecoando notas que ninguém ouviu
            [00:45.00]Se o mundo dorme em seus desvios
            [00:52.00]A nossa onda nunca se partiu
        """.trimIndent(),
        "demo-song-3" to """
            [00:02.00]Pingos finos riscam o para-brisa
            [00:08.00]Luzes vermelhas derretem no chão
            [00:14.50]A chuva no asfalto improvisa
            [00:21.00]Um ritmo calmo pro meu coração
            [00:28.00]Deixa o grave preencher o espaço
            [00:35.00]Cada curva leva a outro lugar
            [00:42.50]Sem mapa, sem pressa, sem laço
            [00:49.00]Só o som da noite pra acompanhar
        """.trimIndent(),
        "demo-song-4" to """
            [00:02.00]Cheiro de café passado na cozinha
            [00:08.50]Agulha pousa leve no vinil
            [00:15.00]A manhã entra pela janelinha
            [00:21.50]Pintando em âmbar o céu de abril
            [00:28.50]Violão afinado em ré maior
            [00:35.00]Conversa mansa sem olhar o relógio
            [00:42.00]Quando o silêncio vira som melhor
            [00:49.00]O domingo inteiro fica em nosso código
        """.trimIndent(),
        "demo-song-5" to """
            [00:02.00]O sol inclina sobre o muro antigo
            [00:09.00]Dourando a poeira que dança no salão
            [00:16.00]Cada acorde guarda um velho abrigo
            [00:23.00]Que cabe inteiro na palma da mão
            [00:30.50]Luz de fim de tarde no teu rosto
            [00:37.00]O vento traz memória de verão
            [00:44.00]Não há pressa quando o dia posto
            [00:51.00]Deixa saudade em forma de canção
        """.trimIndent(),
        "demo-song-6" to """
            [00:02.00]Escrevi três versos num papel dobrado
            [00:08.50]Sem endereço certo pra mandar
            [00:15.50]Ficou no bolso o que não foi falado
            [00:22.00]Esperando o vento decidir levar
            [00:29.00]Cartas sem CEP viram melodia
            [00:36.00]Quando a noite pede calma pra dormir
            [00:43.00]E se o destino ler algum dia
            [00:50.00]Vai saber exatamente onde me ouvir
        """.trimIndent(),
        "demo-song-7" to """
            [00:02.00]Gotas de orvalho na folha quieta
            [00:08.50]Piano elétrico em si menor
            [00:15.00]O jardim respira em linha reta
            [00:22.00]Enquanto o dia acorda ao redor
            [00:29.00]Um contrabaixo caminha devagar
            [00:36.00]Entre sombras verdes no quintal
            [00:43.00]Bastam dois acordes pra acalmar
            [00:50.00]O barulho do mundo lá fora do portal
        """.trimIndent(),
        "demo-song-8" to """
            [00:02.00]Vapor suave no teto de vidro
            [00:08.50]Folhas tropicais filtrando o luar
            [00:15.50]Aqui dentro o tempo é mais comprido
            [00:22.00]Cada compasso convida a ficar
            [00:29.50]Vassourinha desliza na caixa
            [00:36.50]Um saxofone sussurra bem baixo
            [00:43.50]Na estufa o ritmo encaixa
            [00:50.50]E o pensamento encontra seu espaço
        """.trimIndent(),
        "demo-song-9" to """
            [00:02.00]Cortina branca balança na porta
            [00:08.50]Brisa na varanda traz paz pro olhar
            [00:15.00]O que pesava ontem já não importa
            [00:22.00]Deixa a tarde inteira nos levar
            [00:29.00]Um loop suave gira sem parar
            [00:36.00]Como as nuvens lentas pelo céu
            [00:43.00]Só respirar fundo e escutar
            [00:50.00]O som macio de um acorde fiel
        """.trimIndent(),
        "demo-song-10" to """
            [00:02.00]A guitarra acorda com distorção
            [00:08.00]Fogo lento queimando no amplificador
            [00:14.50]Bateria marca firme a direção
            [00:21.00]Sem medo do ruído ou do calor
            [00:27.50]Sobe o refrão até tremer o chão
            [00:34.00]Cada palavra corta o ar em dois
            [00:41.00]Não deixamos nada pra depois
            [00:47.50]O pulso carmesim fala por nós dois
        """.trimIndent(),
        "demo-song-11" to """
            [00:02.00]Cabos enrolados no cimento frio
            [00:08.50]Baixo pesado vibrando na parede
            [00:15.00]Começamos quase por desafio
            [00:21.50]Mas o som cresceu além da sede
            [00:28.50]Eco na garagem vira multidão
            [00:35.00]Quando o prato explode no contratempo
            [00:42.00]A energia toma conta do galpão
            [00:49.00]E faz parar o ponteiro do tempo
        """.trimIndent(),
        "demo-song-12" to """
            [00:02.00]Válvulas quentes brilham no escuro
            [00:09.00]Último amplificador ligado no dez
            [00:16.00]Cada acorde derruba um muro
            [00:23.00]E transforma o cansaço em altivez
            [00:30.00]Quando o feedback sustenta o final
            [00:37.00]Ninguém quer tirar o plug do lugar
            [00:44.00]Porque essa noite foi descomunal
            [00:51.00]E o eco ainda vai continuar
        """.trimIndent(),
        "demo-song-13" to """
            [00:02.00]Um feixe branco gira sobre o mar
            [00:09.00]Farol do sul guiando quem ficou
            [00:16.00]Ondas graves vêm nos abraçar
            [00:23.50]No horizonte onde o azul pousou
            [00:31.00]Camadas lentas sobem no ar frio
            [00:38.00]Como névoa sobre o cais deserto
            [00:45.00]Mesmo longe do porto e do navio
            [00:52.00]A luz do farol parece tão perto
        """.trimIndent(),
        "demo-song-14" to """
            [00:02.00]Água gelada toca a areia escura
            [00:09.00]Maré de inverno sobe sem avisar
            [00:16.00]O vento escreve uma partitura
            [00:23.00]Que só o silêncio sabe decifrar
            [00:30.50]Um pulso fundo bate sob a superfície
            [00:37.50]Calmo como o fundo do oceano
            [00:45.00]E toda pressa perde o alicerce
            [00:52.00]Diante desse azul soberano
        """.trimIndent(),
        "demo-song-15" to """
            [00:02.00]Espuma e sal na linha da maré
            [00:08.50]Pegadas somem antes de secar
            [00:15.50]O som das ondas renova a fé
            [00:22.00]De que tudo volta pro seu lugar
            [00:29.00]Arpejos leves brilham como sol
            [00:36.00]Batendo suave no azul profundo
            [00:43.00]E a calmaria vira o farol
            [00:50.00]Que desacelera o resto do mundo
        """.trimIndent(),
        "demo-song-16" to """
            [00:02.00]Flutuando acima das nuvens de néon
            [00:08.50]Satélite em órbita manda um sinal
            [00:15.00]Vozes distantes em tom de chiffon
            [00:22.00]Desenham constelações no vitral
            [00:29.00]Névoa violeta cobre o horizonte
            [00:36.00]Gravidade zero no nosso olhar
            [00:43.00]Entre a terra e o espaço há uma ponte
            [00:50.00]Feita de reverb pronto pra sonhar
        """.trimIndent(),
        "demo-song-17" to """
            [00:02.00]Através do vidro fosco vejo a cor
            [00:08.50]De uma cidade que nunca adormece
            [00:15.50]O sintetizador respira sem pudor
            [00:22.00]Enquanto a batida leve acontece
            [00:29.00]Detalhes borrados viram poesia
            [00:36.00]Na meia-luz de um quarto silencioso
            [00:43.00]E cada nota guarda a magia
            [00:50.00]De um instante raro e luminoso
        """.trimIndent(),
        "demo-song-18" to """
            [00:02.00]O céu já muda pra um tom lilás
            [00:08.50]Antes do amanhecer tudo é segredo
            [00:15.50]Os passos ecoam pelo cais
            [00:22.00]Onde a noite vai embora sem medo
            [00:29.50]Último acorde fica suspenso
            [00:36.50]Como promessa de um novo dia
            [00:43.50]Nesse silêncio bonito e imenso
            [00:50.50]A música ainda nos guia
        """.trimIndent()
    )

    fun getLyrics(songId: String): SyncedLyrics? {
        val raw = rawLyricsBySongId[songId] ?: return null
        return LrcParser.parse(songId = songId, rawText = raw, source = "Demo LRC")
    }

    private fun buildAlbum(
        id: String,
        title: String,
        artist: String,
        artistId: String,
        year: Int,
        genre: String,
        coverArtId: String,
        isStarred: Boolean
    ): Album {
        val albumSongs = songs.filter { it.albumId == id }
        return Album(
            id = id,
            title = title,
            artist = artist,
            artistId = artistId,
            year = year,
            genre = genre,
            songCount = albumSongs.size,
            durationSeconds = albumSongs.sumOf { it.durationSeconds },
            coverArtId = coverArtId,
            isStarred = isStarred,
            songs = albumSongs
        )
    }

    private fun buildArtist(
        id: String,
        name: String,
        coverArtId: String,
        isStarred: Boolean
    ): Artist {
        val artistAlbums = albums.filter { it.artistId == id }
        return Artist(
            id = id,
            name = name,
            albumCount = artistAlbums.size,
            coverArtId = coverArtId,
            isStarred = isStarred,
            albums = artistAlbums
        )
    }

    private fun buildPlaylist(
        id: String,
        name: String,
        comment: String?,
        coverArtId: String,
        isSmart: Boolean,
        songIds: List<String>
    ): Playlist {
        val songsById = songs.associateBy { it.id }
        val resolvedSongs = songIds.mapNotNull { songsById[it] }
        return Playlist(
            id = id,
            name = name,
            comment = comment,
            songCount = resolvedSongs.size,
            durationSeconds = resolvedSongs.sumOf { it.durationSeconds },
            coverArtId = coverArtId,
            isSmart = isSmart,
            songs = resolvedSongs
        )
    }
}
