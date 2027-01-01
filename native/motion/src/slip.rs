//! Losing one's hold on a ladder and one's footing on stairs, for everyone: people hang by one hand before they let
//! go, the four-legged and the limbless can't hold on to rungs at all, and spiders and fliers never fall off.
//! Java only says what the body is and where; whether and how it goes is decided here.

/// Numbers Java sends, in this order.
pub const SLIP_IN: usize = 18;
/// What happens, which hand still holds, the push away from the wall and the push along the stairs (blocks per tick).
pub const SLIP_OUT: usize = 4;

/// Where the body is.
pub const ON_LADDER: f32 = 1.0;
pub const ON_STAIRS: f32 = 2.0;

/// What the body is like.
#[derive(Clone, Copy, PartialEq, Eq, Debug)]
pub enum Shape {
    /// Two legs and two hands that can take hold.
    Person,
    /// Four legs and no hands: hooves and paws slide off rungs.
    FourLegs,
    /// Spiders and the like climb walls anyway.
    Climber,
    /// Jelly, flame and the like: nothing to hold with.
    Limbless,
    /// Whoever flies does not fall.
    Flier,
}

impl Shape {
    fn read(x: f32) -> Shape {
        [Shape::Person, Shape::FourLegs, Shape::Climber, Shape::Limbless, Shape::Flier]
            .get(x.max(0.0) as usize)
            .copied()
            .unwrap_or(Shape::Person)
    }
}

/// The answers.
pub const NOTHING: f32 = 0.0;
/// One hand lets go and the body hangs from the other.
pub const HANGS: f32 = 1.0;
/// The free hand finds the rung again.
pub const HOLDS_AGAIN: f32 = 2.0;
/// Off the ladder, away from the wall.
pub const FALLS: f32 = 3.0;
/// A foot misses a step and the body goes down the stairs.
pub const TRIPS: f32 = 4.0;

/// Below this drop nobody falls off a ladder: the feet are on the ground.
const LOW: f32 = 1.5;
/// Slips per second of climbing for someone fresh and dry with both hands, and more while moving on the rungs.
const SLIPS: f32 = 0.0015;
const MOVING: f32 = 3.0;
/// Going down quickly, sliding, in blocks per tick.
const FAST_DOWN: f32 = 0.15;
/// How much each thing makes a slip likelier.
const TIRED: f32 = 6.0;
const WET: f32 = 2.5;
const CLUMSY: f32 = 8.0;
const ONE_HAND: f32 = 6.0;
const DARK: f32 = 1.3;
/// A blow takes a hand off the rung at once with this chance for each share of its strength, and a hard one
/// throws the body off.
const KNOCKED: f32 = 0.6;
const HARD_BLOW: f32 = 0.7;
/// Per second, for those who can't hold on to rungs at all: no hands, hooves and paws, or jelly.
const NO_HANDS: f32 = 0.5;
const HOOVES: f32 = 0.7;
const JELLY: f32 = 0.9;
/// Hanging by one hand: how quickly the other finds the rung again, and how quickly the one that holds gives way.
const REGRIPS: f32 = 1.2;
const LETS_GO: f32 = 0.4;
/// Nobody hangs by one hand for longer than this, in seconds.
const MOST_HANGING: f32 = 2.5;
/// Stairs: trips per second running down them, running up, and walking down; and how much each thing adds.
const RUN_DOWN: f32 = 0.04;
const RUN_UP: f32 = 0.02;
const WALK_DOWN: f32 = 0.002;
const RUNS: f32 = 0.08;
const BAD_LEG: f32 = 8.0;
const STAIRS_TIRED: f32 = 3.0;
const STAIRS_CLUMSY: f32 = 5.0;
const STAIRS_WET: f32 = 1.5;
const STAIRS_DARK: f32 = 2.0;
/// Four legs keep their footing far better than two.
const FOUR_FEET: f32 = 0.25;

/// The numbers Java sends for one body.
struct Ask<'a>(&'a [f32]);

impl Ask<'_> {
    fn place(&self) -> f32 {
        self.0[0]
    }
    fn shape(&self) -> Shape {
        Shape::read(self.0[1])
    }
    fn rise(&self) -> f32 {
        self.0[2]
    }
    fn speed(&self) -> f32 {
        self.0[3].abs()
    }
    /// On stairs: 1 going down, -1 going up, 0 neither.
    fn way(&self) -> f32 {
        self.0[4]
    }
    /// How well each hand can hold, 0 (gone or broken) to 1.
    fn grips(&self) -> [f32; 2] {
        [self.0[5].clamp(0.0, 1.0), self.0[6].clamp(0.0, 1.0)]
    }
    fn bad_leg(&self) -> f32 {
        self.0[7].clamp(0.0, 1.0)
    }
    fn tired(&self) -> f32 {
        self.0[8].clamp(0.0, 1.0)
    }
    fn clumsy(&self) -> bool {
        self.0[9] > 0.0
    }
    fn wet(&self) -> bool {
        self.0[10] > 0.0
    }
    fn blow(&self) -> f32 {
        self.0[11].clamp(0.0, 1.0)
    }
    fn drop(&self) -> f32 {
        self.0[12]
    }
    fn dark(&self) -> bool {
        self.0[13] > 0.0
    }
    /// Seconds hanging by one hand, positive when the right one holds and negative for the left, 0 holding on.
    fn hanging(&self) -> f32 {
        self.0[14]
    }
    fn rolls(&self) -> [f32; 2] {
        [self.0[15], self.0[17]]
    }
    fn seconds(&self) -> f32 {
        self.0[16].clamp(0.0, 1.0)
    }
}

/// Chance that something with `per_second` happens within `seconds`.
fn within(per_second: f32, seconds: f32) -> f32 {
    1.0 - (-per_second.max(0.0) * seconds).exp()
}

/// Reads SLIP_IN numbers and writes SLIP_OUT; returns the numbers written.
pub fn slip(input: &[f32], out: &mut [f32]) -> Option<usize> {
    let input = input.get(..SLIP_IN)?;
    let out = out.get_mut(..SLIP_OUT)?;
    if !input.iter().all(|f| f.is_finite()) {
        return None;
    }
    let ask = Ask(input);
    out.fill(0.0);
    let answer = if ask.place() == ON_LADDER {
        ladder(&ask)
    } else if ask.place() == ON_STAIRS {
        stairs(&ask)
    } else {
        [NOTHING, 0.0, 0.0, 0.0]
    };
    out.copy_from_slice(&answer);
    Some(SLIP_OUT)
}

fn ladder(ask: &Ask) -> [f32; SLIP_OUT] {
    let [roll, second] = ask.rolls();
    let dt = ask.seconds();
    let shape = ask.shape();
    if matches!(shape, Shape::Climber | Shape::Flier) || ask.drop() < LOW {
        // Back on the rungs when the ground is under the feet again.
        return if ask.hanging() != 0.0 { [HOLDS_AGAIN, 0.0, 0.0, 0.0] } else { [NOTHING, 0.0, 0.0, 0.0] };
    }
    // Pushed off hard: the higher, the more the body leans out as it goes.
    let off = |violence: f32| [FALLS, 0.0, 0.06 + 0.12 * violence.clamp(0.0, 1.0), 0.0];
    let per_second = match shape {
        Shape::FourLegs => Some(HOOVES),
        Shape::Limbless => Some(JELLY),
        _ => None,
    };
    if let Some(rate) = per_second {
        return if roll < within(rate, dt) { off(0.3) } else { [NOTHING, 0.0, 0.0, 0.0] };
    }
    let grips = ask.grips();
    let tired = ask.tired();
    let hanging = ask.hanging();
    if hanging != 0.0 {
        let hand = if hanging > 0.0 { 0 } else { 1 };
        let free = 1 - hand;
        let holds = grips[hand];
        // The one hand gives way by how tired it is and how long it has held the whole body.
        let lets_go = LETS_GO + 1.5 * tired + 2.0 * (1.0 - holds) + 0.8 * hanging.abs() + if ask.blow() > 0.0 { 2.0 } else { 0.0 };
        if hanging.abs() >= MOST_HANGING || roll < within(lets_go, dt) {
            return off(0.2 + 0.4 * tired);
        }
        let regrips = REGRIPS * grips[free] * (1.0 - 0.7 * tired) * if ask.clumsy() { 0.3 } else { 1.0 };
        if second < within(regrips, dt) {
            return [HOLDS_AGAIN, 0.0, 0.0, 0.0];
        }
        return [NOTHING, hanging.signum(), 0.0, 0.0];
    }
    // Without a hand that holds only the feet are on the rungs.
    if grips[0].max(grips[1]) < 0.2 {
        return if roll < within(NO_HANDS, dt) { off(0.2) } else { [NOTHING, 0.0, 0.0, 0.0] };
    }
    // A blow while climbing.
    let blow = ask.blow();
    if blow >= HARD_BLOW && roll < blow - 0.2 {
        return off(blow);
    }
    let mut rate = SLIPS;
    if ask.rise().abs() > 0.01 {
        rate *= MOVING;
    }
    if ask.rise() < -FAST_DOWN {
        rate *= 2.0;
    }
    rate *= 1.0 + TIRED * tired * tired;
    if ask.wet() {
        rate *= WET;
    }
    if ask.clumsy() {
        rate *= CLUMSY;
    }
    let weaker = grips[0].min(grips[1]);
    rate *= 1.0 + (ONE_HAND - 1.0) * (1.0 - weaker);
    if ask.dark() {
        rate *= DARK;
    }
    let knocked = blow > 0.0 && second < blow * KNOCKED;
    if !knocked && roll >= within(rate, dt) {
        return [NOTHING, 0.0, 0.0, 0.0];
    }
    // The stronger hand keeps hold if it can; a hand too weak to carry the body lets it drop.
    let hand = if grips[0] >= grips[1] { 0 } else { 1 };
    if grips[hand] < 0.3 {
        return off(0.3 + 0.4 * tired);
    }
    [HANGS, if hand == 0 { 1.0 } else { -1.0 }, 0.0, 0.0]
}

fn stairs(ask: &Ask) -> [f32; SLIP_OUT] {
    let shape = ask.shape();
    let way = ask.way();
    if way == 0.0 || matches!(shape, Shape::Climber | Shape::Flier | Shape::Limbless) {
        return [NOTHING, 0.0, 0.0, 0.0];
    }
    let speed = ask.speed();
    let runs = speed > RUNS;
    let mut rate = match (way > 0.0, runs) {
        (true, true) => RUN_DOWN,
        (false, true) => RUN_UP,
        (true, false) => WALK_DOWN,
        (false, false) => WALK_DOWN * 0.5,
    };
    rate *= 1.0 + BAD_LEG * ask.bad_leg();
    rate *= 1.0 + STAIRS_TIRED * ask.tired();
    if ask.clumsy() {
        rate *= STAIRS_CLUMSY;
    }
    if ask.wet() {
        rate *= STAIRS_WET;
    }
    if ask.dark() {
        rate *= STAIRS_DARK;
    }
    if shape == Shape::FourLegs {
        rate *= FOUR_FEET;
    }
    if ask.rolls()[0] >= within(rate, ask.seconds()) {
        return [NOTHING, 0.0, 0.0, 0.0];
    }
    // Down, the body goes on headlong with its speed; up, it falls on the steps in front of it.
    let along = if way > 0.0 { 0.08 + 1.3 * speed } else { 0.04 };
    [TRIPS, 0.0, 0.0, along.min(0.45)]
}

#[cfg(test)]
mod tests {
    use super::*;

    /// Someone two hands strong, dry and fresh, five blocks up a ladder, climbing, with the given rolls.
    fn climber() -> [f32; SLIP_IN] {
        let mut a = [0.0; SLIP_IN];
        (a[0], a[2], a[5], a[6], a[12], a[15], a[16], a[17]) = (ON_LADDER, 0.1, 1.0, 1.0, 5.0, 0.5, 0.25, 0.5);
        a
    }

    fn ask(a: &[f32; SLIP_IN]) -> [f32; SLIP_OUT] {
        let mut out = [9.0; SLIP_OUT];
        assert_eq!(slip(a, &mut out), Some(SLIP_OUT));
        out
    }

    /// How often out of many checks each answer comes, at even rolls.
    fn share(mut a: [f32; SLIP_IN], answer: f32) -> f32 {
        let n = 2000;
        let mut count = 0;
        for i in 0..n {
            a[15] = (i as f32 + 0.5) / n as f32;
            a[17] = ((i * 7919) % n) as f32 / n as f32;
            if ask(&a)[0] == answer {
                count += 1;
            }
        }
        count as f32 / n as f32
    }

    #[test]
    fn a_fresh_climber_nearly_never_slips_and_never_at_the_bottom() {
        assert!(share(climber(), HANGS) < 0.01);
        let mut low = climber();
        (low[12], low[15]) = (1.0, 0.0);
        assert_eq!(ask(&low)[0], NOTHING);
    }

    #[test]
    fn tired_wet_and_the_dead_slip_more_and_one_hand_keeps_hold() {
        let fresh = share(climber(), HANGS);
        let mut worn = climber();
        (worn[8], worn[10]) = (1.0, 1.0);
        let mut dead = climber();
        dead[9] = 1.0;
        assert!(share(worn, HANGS) > 10.0 * fresh.max(0.0005) && share(dead, HANGS) > 4.0 * fresh.max(0.0005));
        let mut slips = climber();
        slips[15] = 0.0;
        let o = ask(&slips);
        assert_eq!((o[0], o[1]), (HANGS, 1.0));
        // The left keeps hold when the right is the worse.
        slips[5] = 0.5;
        assert_eq!(ask(&slips)[1], -1.0);
        // A hand too weak for the body lets it drop.
        (slips[5], slips[6]) = (0.25, 0.25);
        assert_eq!(ask(&slips)[0], FALLS);
    }

    #[test]
    fn hanging_by_one_hand_ends_holding_again_or_falling() {
        let mut hangs = climber();
        (hangs[14], hangs[15], hangs[17]) = (0.5, 0.99, 0.0);
        assert_eq!(ask(&hangs)[0], HOLDS_AGAIN);
        (hangs[15], hangs[17]) = (0.0, 0.99);
        let o = ask(&hangs);
        assert!(o[0] == FALLS && o[2] > 0.0, "{o:?}");
        (hangs[15], hangs[17]) = (0.99, 0.99);
        assert_eq!(ask(&hangs)[..2], [NOTHING, 1.0]);
        hangs[14] = -MOST_HANGING;
        assert_eq!(ask(&hangs)[0], FALLS, "nobody hangs for ever");
        // The tired let go far more often than they find the rung.
        let mut tired = hangs;
        (tired[14], tired[8]) = (0.3, 1.0);
        assert!(share(tired, FALLS) > 2.0 * share(tired, HOLDS_AGAIN));
    }

    #[test]
    fn hooves_jelly_and_no_hands_fall_off_and_spiders_and_fliers_never() {
        let mut cow = climber();
        cow[1] = 1.0;
        let mut slime = climber();
        slime[1] = 3.0;
        let mut armless = climber();
        (armless[5], armless[6]) = (0.0, 0.0);
        for (a, most) in [(cow, 0.2), (slime, 0.25), (armless, 0.15)] {
            let s = share(a, FALLS);
            assert!(s > 0.1 && s < most, "{s}");
            assert_eq!(share(a, HANGS), 0.0, "nothing to hang from");
        }
        for shape in [2.0, 4.0] {
            let mut a = climber();
            (a[1], a[15]) = (shape, 0.0);
            assert_eq!(ask(&a)[0], NOTHING);
        }
    }

    #[test]
    fn a_hard_blow_throws_a_climber_off_and_a_light_one_takes_a_hand_away() {
        let mut hit = climber();
        (hit[11], hit[15]) = (1.0, 0.1);
        assert_eq!(ask(&hit)[0], FALLS);
        (hit[11], hit[15], hit[17]) = (0.4, 0.99, 0.1);
        assert_eq!(ask(&hit)[0], HANGS);
    }

    fn walker(way: f32, speed: f32) -> [f32; SLIP_IN] {
        let mut a = [0.0; SLIP_IN];
        (a[0], a[3], a[4], a[5], a[6], a[15], a[16], a[17]) = (ON_STAIRS, speed, way, 1.0, 1.0, 0.5, 1.0, 0.5);
        a
    }

    #[test]
    fn running_down_stairs_trips_more_than_walking_and_a_bad_leg_most() {
        let run = share(walker(1.0, 0.2), TRIPS);
        let walk = share(walker(1.0, 0.05), TRIPS);
        let up = share(walker(-1.0, 0.2), TRIPS);
        let mut hurt = walker(1.0, 0.2);
        hurt[7] = 1.0;
        let mut cow = walker(1.0, 0.2);
        cow[1] = 1.0;
        assert!(run > 3.0 * walk && run > up && share(hurt, TRIPS) > 3.0 * run && share(cow, TRIPS) < run, "{run} {walk} {up}");
        let mut trips = walker(1.0, 0.2);
        trips[15] = 0.0;
        let o = ask(&trips);
        assert!(o[0] == TRIPS && o[3] > 0.2, "{o:?}");
        let mut still = walker(0.0, 0.2);
        still[15] = 0.0;
        assert_eq!(ask(&still)[0], NOTHING);
    }

    #[test]
    fn refuses_nonsense() {
        let mut a = climber();
        a[3] = f32::NAN;
        assert!(slip(&a, &mut [0.0; SLIP_OUT]).is_none());
        assert!(slip(&a[..5], &mut [0.0; SLIP_OUT]).is_none());
        assert!(slip(&climber(), &mut [0.0; 2]).is_none());
    }
}
