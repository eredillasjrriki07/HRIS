import { configureStore, createListenerMiddleware } from "@reduxjs/toolkit";
import { useDispatch, useSelector } from "react-redux";
import { api } from "@/lib/api/identityApi";
import filters from "./filtersSlice";
import notice from "./noticeSlice";
import session, { signedOut } from "./sessionSlice";

export function createStore() {
  const listener = createListenerMiddleware();
  // The next person on this computer must not see the data of the previous one.
  listener.startListening({
    actionCreator: signedOut,
    effect: (_, { dispatch }) => {
      dispatch(api.util.resetApiState());
    },
  });
  return configureStore({
    reducer: { session, notice, filters, [api.reducerPath]: api.reducer },
    middleware: (defaults) => defaults().prepend(listener.middleware).concat(api.middleware),
  });
}

export type AppStore = ReturnType<typeof createStore>;
export type RootState = ReturnType<AppStore["getState"]>;
export type AppDispatch = AppStore["dispatch"];

export const useAppDispatch = useDispatch.withTypes<AppDispatch>();
export const useAppSelector = useSelector.withTypes<RootState>();
