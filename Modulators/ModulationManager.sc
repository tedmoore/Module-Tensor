ModulationManager {
	const updateGui = \updateGui;
	classvar modulators, <moduleTensor, <win, class2modulatorType;

	*initClass {
		class2modulatorType = IdentityDictionary.new;

		class2modulatorType[MT_Slider] = ModulatorHandle;
		class2modulatorType[MT_NumberBox] = ModulatorHandle;
		class2modulatorType[MT_Toggle] = ModulatorToggle;
		class2modulatorType[MT_Button] = ModulatorButton;

		modulators = List.new;
	}

	*new {
		arg moduleTensor_;
		moduleTensor = moduleTensor_;
		win = Window("Modulation Manager",Rect(1059,355,Modulator.viewWidth + 20,500),scroll:true).front;
	}

	*reflow {
		var y = 22;



		defer{
			modulators.do{
				arg m;
				var bool;



				bool = m.activeLayers[moduleTensor.currentLayer];



				m.visible(bool);

				if(bool){

					m.view.moveTo(2,y);
					y = y + Modulator.viewHeight;

				};
			};
		}
	}

	*add {
		arg guiAddress;
		var guiAddressClass = HIDManager.guis[guiAddress].class;
		var newmodclass = class2modulatorType[guiAddressClass];

		Assert(
			newmodclass.notNil,
			"% class of gui at % (guiAddressClass) is not found as an option for connecting a Modulator to. The class is not found as a key in the 'class2moulator' IdentityDictionary.".format(thisMethod)
		);

		modulators.add(newmodclass.new(guiAddress,this));
		this.reflow;
	}

	*remove {
		arg guiAddress;

		modulators = modulators.reject{
			arg mod;
			var bool = (mod.guiAddress == guiAddress);
			if(bool){mod.free};
			bool;
		};
		this.reflow;
	}

	*save {
		var dict = IdentityDictionary.new;
		dict[\modulators] = modulators.collect{arg mod; mod.save};
		dict[\winBounds] = win.bounds;
		^dict;
	}

	*load {
		arg dict, loadMode;

		if(loadMode == StateSaver.systemLoad){
			win.bounds_(dict[\winBounds] ? win.bounds);

			if(dict[\modulators].notNil){

				dict[\modulators].do{
					arg mod, i;
					if(mod[\modulatorType].notNil && mod[\guiAddress].notNil){
						modulators = modulators.add(mod[\modulatorType].new(mod[\guiAddress],this,mod,loadMode));
					}{
						"% missing needed information. type: %\t\tguiAddress: %".format(thisMethod,mod[\type],mod[\guiAddress]).warn;
					};
				};
			};
		}
	}
}