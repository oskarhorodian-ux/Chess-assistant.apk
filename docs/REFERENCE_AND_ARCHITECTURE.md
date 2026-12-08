# Functional reference and implementation plan

## Reference review

The public Google Play listing for Chess & Checkers Assistant describes on-device Stockfish 19 analysis, a best-move arrow, evaluation/mate display, alternative lines, move grading, game reports, PGN support and an optional overlay. These are treated as feature references only.

## Implementation stages

1. **Build baseline:** Android project, reproducible CI build and permission state handling.
2. **Chess rules:** use a maintained, licensed chess rules library for legal moves, FEN and PGN. Add unit tests for castling, en passant, promotion, checkmate, stalemate and invalid FEN.
3. **Engine:** integrate Stockfish 19 through UCI, bundle the required GPLv3 notices and source offer, and test the engine process lifecycle.
4. **Study board:** board interaction, move list, undo/redo, FEN/PGN import/export.
5. **Analysis:** best line, evaluation, mate score and bounded analysis controls.
6. **Learning tools:** move classification, game review and explanations based on engine evaluations.
7. **Optional overlay:** user-controlled overlay for personal/offline study only, with explicit Android permission and a clear stop control.

## Reliability requirements

- No hand-written partial chess legality implementation.
- All engine communication is asynchronous and cancellable.
- Engine process is stopped when analysis ends or the app is closed.
- Memory, threads and analysis time have safe defaults for mid-range phones.
- UI remains usable if engine startup or position parsing fails.
- No network is required for local analysis.

## Not in scope

- Reading active competitive games on third-party chess services.
- Giving move recommendations during live games against other people.
- Automatically making moves on another app's board.
- Copying proprietary source code, branding, screenshots or assets from the reference app.
