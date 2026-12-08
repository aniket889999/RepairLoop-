import { createSlice, type PayloadAction } from '@reduxjs/toolkit';

export const MAX_COMPARE = 4;

/** Parts picked for side-by-side comparison; kept in the store so the choice survives navigation. */
export interface CompareState {
  deviceModelId: number | null;
  partIds: number[];
}

const initialState: CompareState = { deviceModelId: null, partIds: [] };

const compareSlice = createSlice({
  name: 'compare',
  initialState,
  reducers: {
    modelChosen(state, action: PayloadAction<number | null>) {
      if (state.deviceModelId !== action.payload) {
        state.deviceModelId = action.payload;
        state.partIds = [];
      }
    },
    togglePart(state, action: PayloadAction<number>) {
      const id = action.payload;
      if (state.partIds.includes(id)) state.partIds = state.partIds.filter((x) => x !== id);
      else if (state.partIds.length < MAX_COMPARE) state.partIds.push(id);
    },
    clearCompare(state) {
      state.partIds = [];
    },
  },
});

export const { modelChosen, togglePart, clearCompare } = compareSlice.actions;
export default compareSlice.reducer;
