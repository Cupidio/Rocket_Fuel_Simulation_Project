import java.util.ArrayList;

public class loadFuelSimDB {
    private ArrayList<Prelim> pre;
    private ArrayList<Final> fin;
    private ArrayList<CFDStateRecord> cfd;

    public loadFuelSimDB() {
        pre = new ArrayList<>();
        fin = new ArrayList<>();
        cfd = new ArrayList<>();
    }

    public void addPrelim(Prelim prelim) {
        pre.add(prelim);
    }

    public void addFinal(Final finalState) {
        fin.add(finalState);
    }

    public void addCFD(CFDStateRecord cfdState) {
        cfd.add(cfdState);
    }

    public ArrayList<Prelim> getPrelimStates() {
        return pre;
    }

    public ArrayList<Final> getFinalStates() {
        return fin;
    }

    public ArrayList<CFDStateRecord> getCFDStates() {
        return cfd;
    }

    public Prelim findPrelimByID(String id) {
        for (Prelim p : pre) {
            if (p.getId() == Integer.parseInt(id)) {
                return p;
            }
        }
        return null;
    }

    public Final findFinalByID(String id) {
        for (Final f : fin) {
            if (f.getId() == Integer.parseInt(id)) {
                return f;
            }
        }
        return null;
    }

    public CFDStateRecord findCFDByID(String id) {
        for (CFDStateRecord c : cfd) {
            if (c.getId() == Integer.parseInt(id)) {
                return c;
            }
        }
        return null;
    }

    public int createNextSimId() {
        int maxId = 0;
        for (Prelim p : getPrelimStates()) {
            if (p.getId() > maxId) {
                maxId = p.getId();
            }
        }
        for (Final f : getFinalStates()) {
            if (f.getId() > maxId) {
                maxId = f.getId();
            }
        }
        for (CFDStateRecord c : getCFDStates()) {
            if (c.getId() > maxId) {
                maxId = c.getId();
            }
        }
        return maxId + 1;
    }

}
