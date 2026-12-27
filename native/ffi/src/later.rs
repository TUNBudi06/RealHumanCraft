//! Bodies far from everyone: their time passes on the thread for unimportant work, and Java fetches the result later.

use std::collections::HashMap;
use std::sync::mpsc::{channel, Receiver, TryRecvError};

use jni::sys::jint;

use crate::panics::{guarded, Part, PANICKED};

/// Batches on their way, by the number Java got for each.
#[derive(Default)]
pub struct Batches {
    away: HashMap<jint, Receiver<(jint, Vec<f32>)>>,
    last: jint,
}

pub enum Answer {
    NotYet,
    /// The code for Java, and the floats when it is a success.
    Done(jint, Vec<f32>),
}

impl Batches {
    /// Starts one batch. Returns its number, which is above 0.
    pub fn start(&mut self, input: Vec<f32>, room: usize) -> jint {
        self.last = self.last % jint::MAX + 1;
        let (sender, result) = channel();
        self.away.insert(self.last, result);
        rhc_pace::crew::later(move || {
            let mut output = vec![0.0; room];
            let code = guarded(Part::Vitals, || rhc_physiology::tick(&input, &mut output)?.try_into().ok());
            // Nobody waits any more when the world was closed.
            let _ = sender.send((code, output));
        });
        self.last
    }

    pub fn take(&mut self, number: jint) -> Option<Answer> {
        let answer = match self.away.get(&number)?.try_recv() {
            Err(TryRecvError::Empty) => return Some(Answer::NotYet),
            Err(TryRecvError::Disconnected) => Answer::Done(PANICKED, vec![]),
            Ok((code, output)) => Answer::Done(code, output),
        };
        self.away.remove(&number);
        Some(answer)
    }

    pub fn clear(&mut self) {
        self.away.clear();
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn a_batch_comes_back_once() {
        let mut batches = Batches::default();
        let numbers = [batches.start(vec![], 0), batches.start(vec![3.0], 0)];
        for (number, wanted) in numbers.into_iter().zip([0, -1]) {
            let answer = loop {
                match batches.take(number).expect("it is on its way") {
                    Answer::NotYet => std::thread::yield_now(),
                    Answer::Done(code, _) => break code,
                }
            };
            assert_eq!(answer, wanted, "an empty batch is fine, a broken one is refused");
            assert!(batches.take(number).is_none());
        }
    }
}
