MT_InputBusAssign {

	classvar <id2bus;
	var <outbus, currentBussesDict, <synth, pum, busSink, <view, privateBus;

	*initClass {
		id2bus = IdentityDictionary.new;

		StartUp.defer {
			SynthDef(\cm_input_bus_funnel,{
				arg inBus, outBus, pauseGate = 1, gate = 1;
				var sig = In.ar(inBus,ModuleTensor.numChannelsPerBus) * EnvGen.kr(Env.asr(0.03,1,0.03),pauseGate,doneAction:1);
				sig = sig * EnvGen.kr(Env.asr(0.03,1,0.03),gate,doneAction:2);
				Out.ar(outBus,sig);
			}).add;
		}
	}

	*registerBus {
		arg bus, identifier, nameString;
		id2bus[identifier] = (
			bus:bus,
			nameString:nameString
		);
	}

	*new {
		arg target, addAction = 'addToHead', parent, identifier;
		^super.new.init(target, addAction, parent, identifier);
	}

	init {
		arg target, addAction, parent, identifier;

		parent.addSaveItem(identifier,this);

		outbus = Bus.audio(target.server,ModuleTensor.numChannelsPerBus);
        privateBus = Bus.audio(target.server,ModuleTensor.numChannelsPerBus);

		currentBussesDict = Dictionary.new;

		synth = Synth.newPaused(\cm_input_bus_funnel,[
			\inBus,privateBus,
			\outBus,outbus,
			\pauseGate,0
		],target,addAction);

		busSink = DragSink()
		.string_("0")
		.maxWidth_(40)
		.receiveDragHandler_{
			arg uview, x, y;
			this.addBus(View.currentDrag);
		};

		pum = PopUpMenu()
		.allowsReselection_(true)
		.items_([])
		.action_{
			arg pum_;
			if(pum_.value > 0){this.removeBus(pum_.item)};
		};

		view = HLayout(pum,busSink);

		this.updatePumItems;
	}

	visible {
		arg bool;
		busSink.visible_(bool);
		pum.visible_(bool);
	}

	asView {
		^view;
	}

	updatePumItems {
		pum.items_(["N Inputs:"] ++ currentBussesDict.keys.asArray);
		busSink.string_(currentBussesDict.size);
	}

	addBus {
		arg id;
		var info = MT_InputBusAssign.id2bus[id];

		if(currentBussesDict[info.nameString].isNil){

			currentBussesDict[info.nameString] = (
				sy:Synth(\cm_input_bus_funnel,[\inBus,info.bus,\outBus,privateBus],synth,\addBefore),
				bus:info.bus,
                id:id
			);

			this.updatePumItems;
			this.setFunnelSynthRun(true);

		}{
			"Bus % already included".format(info.nameString).warn;
		};
	}

	setFunnelSynthRun {
		arg bool;
		if(bool){ synth.run };
		synth.set(\pauseGate,bool.asInteger);
	}


	removeBus {
		arg busString;

		currentBussesDict[busString].sy.set(\gate,0);
		currentBussesDict.removeAt(busString);

		this.updatePumItems;

		if(currentBussesDict.size == 0){
			this.setFunnelSynthRun(false);
		};
	}

	run {
		arg bool;
		if(bool){
			if(currentBussesDict.size > 0){
				this.setFunnelSynthRun(true);
			};
		}{
			this.setFunnelSynthRun(false);
		};
	}

    save {
        ^currentBussesDict.collect{arg b; b.id};
    }

    load {
        arg array, mode;

		if(mode == StateSaver.systemLoad){ array.do{arg id; this.addBus(id) } };
    }

	loadWinBounds {
		// does nothing. dummy method to allow for polymorphism
	}
}