package com.patulod.core.model.sample

import com.patulod.core.model.Errand
import com.patulod.core.model.ErrandCategory
import com.patulod.core.model.ErrandStatus
import com.patulod.core.model.GeoPoint
import com.patulod.core.model.Money
import com.patulod.core.model.Offer
import com.patulod.core.model.Place
import com.patulod.core.model.Rider
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/**
 * Fixture data that stands in for the API until the Laravel backend exists.
 *
 * It follows the same privacy rules the real payloads will: an open errand on
 * the rider feed carries the drop-off area only, with no street, no customer
 * name and no number.
 */
object SampleData {

    private val today: LocalDate = LocalDate.of(2026, 11, 25)

    private fun at(hour: Int, minute: Int): LocalDateTime = LocalDateTime.of(today, LocalTime.of(hour, minute))

    /** The "current time" the fixtures are written against. */
    val now: LocalDateTime = at(14, 44)

    val jun = Rider(
        name = "Jun Dela Cruz",
        phone = "0917 555 0101",
        ratingAverage = 4.9,
        ratingCount = 128,
        completedErrands = 214,
        verified = true,
        vehicle = "Motorcycle · NBC 1234",
    )

    private val mark = Rider(
        name = "Mark Bautista",
        phone = "0918 222 3344",
        ratingAverage = 4.7,
        ratingCount = 41,
        completedErrands = 63,
        verified = true,
        vehicle = "Motorcycle · NGE 7421",
    )

    private val rose = Rider(
        name = "Rose Bayan",
        phone = "0919 333 7788",
        ratingAverage = 4.8,
        ratingCount = 77,
        completedErrands = 102,
        verified = true,
        vehicle = "Motorcycle · AAB 4521",
    )

    /**
     * Where the fixture places are, geocoded with Mapbox Search Box (November
     * 2026). The homes are only their streets: Kayang St and Marcoville St.
     */
    private object Spot {
        val home = GeoPoint(16.41458, 120.59445)
        val lopezBldg = GeoPoint(16.41312, 120.59666)
        val puregold = GeoPoint(16.41674, 120.59613)
        val cityMarket = GeoPoint(16.41509, 120.59559)
        val portaVaga = GeoPoint(16.41191, 120.59846)
        val km5Pico = GeoPoint(16.44202, 120.60130)
        val smCity = GeoPoint(16.40882, 120.59918)
        val mercuryDrug = GeoPoint(16.41366, 120.59586)
        val goodTaste = GeoPoint(16.41192, 120.59192)
        val goodShepherd = GeoPoint(16.42184, 120.62570)
        val marcoville = GeoPoint(16.40664, 120.60287)
        val burnhamPark = GeoPoint(16.40909, 120.59499)
        val baguioGeneral = GeoPoint(16.40105, 120.59532)
        val laTrinidadHall = GeoPoint(16.44975, 120.58975)
        val strawberryFarm = GeoPoint(16.45808, 120.58778)
    }

    /** The customer's saved addresses, offered as ride pickups. */
    val savedPlaces: List<Place> = listOf(
        Place("Home", "12 Kayang St, Sto. Tomas Proper", "Baguio City", landmark = "Green gate beside the sari-sari store", point = Spot.home),
        Place("Work", "3F Lopez Bldg, Session Rd", "Baguio City", point = Spot.lopezBldg),
    )

    /** Well-known places, offered as ride destinations until place search exists. */
    val destinations: List<Place> = listOf(
        Place("SM City Baguio", "Luneta Hill, Upper Session Rd", "Baguio City", point = Spot.smCity),
        Place("Burnham Park", "Jose Abad Santos Dr", "Baguio City", point = Spot.burnhamPark),
        Place("Baguio General Hospital", "Gov. Pack Rd", "Baguio City", point = Spot.baguioGeneral),
        Place("La Trinidad Municipal Hall", "Km 5, Pico", "La Trinidad", point = Spot.laTrinidadHall),
        Place("Strawberry Farm", "Km 6, Betag", "La Trinidad", point = Spot.strawberryFarm),
    )

    /** The areas Komyuter serves (plan §7). */
    val serviceAreas: List<String> = listOf("Baguio City", "La Trinidad")

    /**
     * Three riders' quotes on [errand], built around the customer's suggestion.
     * A ride's minutes are how soon the rider can reach the pickup.
     */
    fun offersFor(errand: Errand): List<Offer> {
        val ride = errand.category.isRide
        val base = (errand.suggestedBudget ?: Money.pesos(if (ride) 70 else 90)).centavos / 100
        return listOf(
            Offer(
                id = "${errand.id}-jun",
                errandId = errand.id,
                rider = jun,
                fee = Money.pesos(base),
                minutes = if (ride) 6 else 30,
                note = if (ride) "Near Session Rd now. I have a spare helmet." else "I can go now.",
            ),
            Offer(
                id = "${errand.id}-rose",
                errandId = errand.id,
                rider = rose,
                fee = Money.pesos((base - 10).coerceAtLeast(30)),
                minutes = if (ride) 9 else 40,
                note = if (ride) "Coming from Aurora Hill." else null,
            ),
            Offer(
                id = "${errand.id}-mark",
                errandId = errand.id,
                rider = mark,
                fee = Money.pesos(base + 15),
                minutes = if (ride) 4 else 20,
                note = if (ride) "Two streets away." else "Fastest route I know, avoids the market traffic.",
            ),
        )
    }

    /** The customer's errands, newest first. */
    val customerErrands: List<Errand> = listOf(
        Errand(
            id = "e1042",
            code = "PT-1042",
            category = ErrandCategory.Pabili,
            status = ErrandStatus.DeliveringOrInProgress,
            description = "Rice 5 kg, eggs (1 tray), cooking oil 1 L, dish soap",
            pickup = Place("Puregold Magsaysay", "Magsaysay Ave", "Baguio City", point = Spot.puregold),
            dropoff = Place(
                label = "Home",
                address = "12 Kayang St, Sto. Tomas Proper",
                area = "Baguio City",
                landmark = "Green gate beside the sari-sari store",
                point = Spot.home,
            ),
            postedAt = at(14, 10),
            estimatedDoneAt = at(15, 5),
            agreedFee = Money.pesos(100),
            purchaseBudget = Money.pesos(500),
            itemCount = 4,
            rider = jun,
            paymentMethod = "Cash",
        ),
        Errand(
            id = "e1044",
            code = "PT-1044",
            category = ErrandCategory.FoodPickup,
            status = ErrandStatus.Open,
            description = "Two orders of pinikpikan, already paid for at the counter",
            pickup = Place("Baguio City Market", "Magsaysay Ave", "Baguio City", point = Spot.cityMarket),
            dropoff = Place("Office", "3F Lopez Bldg, Session Rd", "Baguio City", point = Spot.lopezBldg),
            postedAt = at(14, 32),
            suggestedBudget = Money.pesos(80),
            itemCount = 2,
            offerCount = 3,
        ),
        Errand(
            id = "e1039",
            code = "PT-1039",
            category = ErrandCategory.Parcel,
            status = ErrandStatus.OnTheWay,
            description = "Signed documents in a brown envelope",
            pickup = Place("Session Road office", "2F Porta Vaga Bldg, Session Rd", "Baguio City", point = Spot.portaVaga),
            dropoff = Place("Km 5 office", "Km 5, Pico", "La Trinidad", point = Spot.km5Pico),
            postedAt = at(13, 40),
            estimatedDoneAt = at(14, 50),
            agreedFee = Money.pesos(120),
            itemCount = 1,
            rider = mark,
            paymentMethod = "GCash",
        ),
        Errand(
            id = "e1031",
            code = "PT-1031",
            category = ErrandCategory.Parcel,
            status = ErrandStatus.Completed,
            description = "Laptop charger left at the office",
            pickup = Place("Office", "3F Lopez Bldg, Session Rd", "Baguio City", point = Spot.lopezBldg),
            dropoff = Place("Home", "12 Kayang St, Sto. Tomas Proper", "Baguio City", point = Spot.home),
            postedAt = at(9, 15),
            estimatedDoneAt = at(9, 55),
            agreedFee = Money.pesos(90),
            itemCount = 1,
            rider = jun,
            paymentMethod = "Cash",
        ),
    )

    /**
     * Open errands as a rider browsing the feed sees them.
     *
     * A ride's pickup is withheld as well as its destination, because a ride
     * usually starts at somebody's home. Only the areas show until assignment.
     */
    val riderFeed: List<Errand> = listOf(
        Errand(
            id = "e1053",
            code = "PT-1053",
            category = ErrandCategory.Ride,
            status = ErrandStatus.Open,
            description = "One passenger with a small backpack",
            pickup = Place("Pickup", address = null, area = "Aurora Hill, Baguio City"),
            dropoff = Place("Destination", address = null, area = "Km 5, La Trinidad"),
            postedAt = at(14, 41),
            suggestedBudget = Money.pesos(90),
            distanceKm = 6.1,
        ),
        Errand(
            id = "e1050",
            code = "PT-1050",
            category = ErrandCategory.Parcel,
            status = ErrandStatus.Open,
            description = "A shoebox-sized package, under 2 kg",
            pickup = Place("SM City Baguio", "Luneta Hill, Upper Session Rd", "Baguio City", point = Spot.smCity),
            dropoff = Place("Drop-off", address = null, area = "Pico, La Trinidad"),
            postedAt = at(14, 38),
            suggestedBudget = Money.pesos(120),
            itemCount = 1,
            distanceKm = 5.6,
        ),
        Errand(
            id = "e1051",
            code = "PT-1051",
            category = ErrandCategory.Pabili,
            status = ErrandStatus.Open,
            description = "Paracetamol, a box of face masks and two bottles of water",
            pickup = Place("Mercury Drug", "Session Rd", "Baguio City", point = Spot.mercuryDrug),
            dropoff = Place("Drop-off", address = null, area = "Aurora Hill, Baguio City"),
            postedAt = at(14, 30),
            purchaseBudget = Money.pesos(350),
            itemCount = 3,
            distanceKm = 1.9,
        ),
        Errand(
            id = "e1052",
            code = "PT-1052",
            category = ErrandCategory.FoodPickup,
            status = ErrandStatus.Open,
            description = "One family pack, order under the name Santos",
            pickup = Place("Good Taste", "Carino St", "Baguio City", point = Spot.goodTaste),
            dropoff = Place("Drop-off", address = null, area = "Bakakeng, Baguio City"),
            postedAt = at(14, 21),
            suggestedBudget = Money.pesos(70),
            itemCount = 1,
            distanceKm = 2.4,
        ),
    )

    /** The errand the rider is carrying. Assigned, so the full address and contact are known. */
    val riderActive: Errand = Errand(
        id = "e1048",
        code = "PT-1048",
        category = ErrandCategory.Pabili,
        status = ErrandStatus.Assigned,
        description = "Strawberry jam 2 jars, ube halaya 250 g, peanut brittle",
        pickup = Place("Good Shepherd", "Gibraltar Rd, Mines View", "Baguio City", point = Spot.goodShepherd),
        dropoff = Place(
            label = "Maria's house",
            address = "88 Marcoville, Sto. Tomas",
            area = "Baguio City",
            landmark = "Blue house after the waiting shed",
            point = Spot.marcoville,
        ),
        postedAt = at(14, 2),
        estimatedDoneAt = at(15, 10),
        agreedFee = Money.pesos(110),
        purchaseBudget = Money.pesos(640),
        itemCount = 3,
        distanceKm = 4.2,
        customerName = "Maria Santos",
        customerPhone = "0917 123 4567",
        paymentMethod = "Cash",
    )
}
